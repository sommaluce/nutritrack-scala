package database

import java.nio.charset.StandardCharsets
import java.nio.file.{Files, Path, StandardOpenOption}
import java.sql.{Connection, DriverManager, ResultSet, SQLException}
import java.time.LocalDate
import java.util.{Locale, UUID}
import models.*
import scala.io.Source
import scala.util.Using

/** Local SQLite adapter. Journal entries hold snapshots of the catalog data they used. */
final class FoodDatabase(path: Path):
  private val location = path.toAbsolutePath.normalize()
  Files.createDirectories(location.getParent)
  private val url = s"jdbc:sqlite:$location"

  private val nutrients = Vector("calories", "protein", "carbs", "fat", "fiber", "sugar", "sodium")
  private val columns = nutrients.mkString(", ")
  private val declarations = nutrients.map(name => s"$name TEXT NOT NULL").mkString(", ")
  initialize()

  def foods(filter: FoodFilter = FoodFilter()): Vector[Food] =
    connect: connection =>
      val all = query(connection, "SELECT * FROM foods ORDER BY name COLLATE NOCASE, id")(readFood)
      all.filter(filter.matches)

  def addFood(name: String, category: Category, data: NutritionData): Unit =
    val clean = name.strip()
    require(clean.nonEmpty && clean.length <= 80, "Food name must contain 1–80 characters")
    require(data.values.forall(value => value >= 0 && value <= 999999), "Nutrient values are out of range")
    connect: connection =>
      if insertFood(connection, clean, category, data) == 0 then
        throw IllegalArgumentException("A food with this name already exists")

  def removeFood(id: Long): Unit =
    connect(connection => execute(connection, "DELETE FROM foods WHERE id=?", Seq(id)))
    ()

  def log(day: LocalDate, meal: Meal, foodId: Long, grams: BigDecimal): Unit =
    validateGrams(grams)
    connect: connection =>
      val added = execute(connection, s"""
        INSERT INTO entries(day, meal, food, grams, $columns)
        SELECT ?, ?, name, ?, $columns FROM foods WHERE id=?
      """, Seq(day.toString, meal.toString, decimal(grams), foodId))
      if added == 0 then throw IllegalArgumentException("This food is no longer in the catalog")

  def entries(from: LocalDate, through: LocalDate): Vector[Entry] =
    require(!from.isAfter(through), "Start date must be on or before the end date")
    connect(connection => query(connection, "SELECT * FROM entries WHERE day BETWEEN ? AND ? ORDER BY day, id",
      Seq(from.toString, through.toString))(readEntry))

  def editEntry(id: Long, day: LocalDate, meal: Meal, grams: BigDecimal): Unit =
    validateGrams(grams)
    connect: connection =>
      val changed = execute(connection, "UPDATE entries SET day=?, meal=?, grams=? WHERE id=?",
        Seq(day.toString, meal.toString, decimal(grams), id))
      require(changed == 1, "This entry is no longer in the journal")

  def removeEntry(id: Long): Unit =
    connect(connection => execute(connection, "DELETE FROM entries WHERE id=?", Seq(id)))
    ()

  def logMeal(day: LocalDate, meal: Meal, portions: Vector[Portion]): Unit =
    validateMeal(portions)
    transact: connection =>
      portions.foreach: portion =>
        val values = Seq(day.toString, meal.toString, portion.food, decimal(portion.grams)) ++
          portion.per100g.values.map(decimal)
        execute(connection, s"INSERT INTO entries(day, meal, food, grams, $columns) VALUES (${bindings(values)})", values)

  def saveMeal(name: String, portions: Vector[Portion]): Unit =
    val clean = name.strip()
    require(clean.nonEmpty && clean.length <= 60, "Saved meal name must contain 1–60 characters")
    validateMeal(portions)
    transact: connection =>
      val added = execute(connection, s"""INSERT INTO saved_meals(name, name_key) VALUES(?, ?)
        ON CONFLICT(name_key) DO NOTHING""", Seq(clean, nameKey(clean)))
      require(added == 1, "A saved meal with this name already exists")
      val id = query(connection, "SELECT last_insert_rowid()")(_.getLong(1)).head
      portions.zipWithIndex.foreach: (portion, position) =>
        val values = Seq(id, position, portion.food, decimal(portion.grams)) ++ portion.per100g.values.map(decimal)
        execute(connection,
          s"INSERT INTO saved_portions(meal_id, position, food, grams, $columns) VALUES (${bindings(values)})", values)

  def savedMeals: Vector[SavedMeal] =
    connect(connection => query(connection, "SELECT id, name FROM saved_meals ORDER BY name_key")
      (row => SavedMeal(row.getLong("id"), row.getString("name"))))

  def savedPortions(meal: SavedMeal): Vector[Portion] =
    connect(connection => query(connection, "SELECT * FROM saved_portions WHERE meal_id=? ORDER BY position",
      Seq(meal.id))(readPortion))

  def removeSavedMeal(meal: SavedMeal): Unit =
    connect(connection => execute(connection, "DELETE FROM saved_meals WHERE id=?", Seq(meal.id)))
    ()

  def favoriteIds: Set[Long] =
    connect(connection => query(connection, "SELECT food_id FROM favorites")(_.getLong(1)).toSet)

  def setFavorite(id: Long, favorite: Boolean): Unit =
    connect: connection =>
      if favorite then execute(connection, "INSERT OR IGNORE INTO favorites(food_id) VALUES (?)", Seq(id))
      else execute(connection, "DELETE FROM favorites WHERE food_id=?", Seq(id))
    ()

  def frequentFoodNames: Vector[String] =
    connect: connection =>
      query(connection, "SELECT food FROM entries GROUP BY food ORDER BY COUNT(*) DESC, MAX(day) DESC, MAX(id) DESC")
        (_.getString(1)).map(nameKey).distinct.take(5)

  def recentFoodNames: Vector[String] =
    connect: connection =>
      query(connection, "SELECT food FROM entries GROUP BY food ORDER BY MAX(day) DESC, MAX(id) DESC")
        (_.getString(1)).map(nameKey).distinct.take(5)

  def exportCsv(target: Path): Unit =
    val entries = connect(connection => query(connection, "SELECT * FROM entries ORDER BY day, id")(readEntry))
    val writer = Files.newBufferedWriter(target, StandardCharsets.UTF_8,
      StandardOpenOption.CREATE_NEW, StandardOpenOption.WRITE)
    Using.resource(writer): output =>
      val header = Vector("date", "meal", "food", "grams", "kcal", "protein_g", "carbs_g", "fat_g",
        "fiber_g", "sugar_g", "sodium_mg")
      output.write(header.mkString(",") + "\r\n")
      entries.foreach: entry =>
        val food = entry.food.dropWhile(_.isWhitespace)
        val safeName = if food.headOption.exists("=+-@".contains(_)) then "'" + entry.food else entry.food
        val cells = Vector(entry.day.toString, entry.meal.toString, safeName, decimal(entry.grams)) ++
          entry.nutrition.values.map(decimal)
        output.write(cells.map(cell => "\"" + cell.replace("\"", "\"\"") + "\"").mkString(",") + "\r\n")

  def backup(target: Path): Unit =
    Files.createFile(target)
    try connect(connection => execute(connection, "VACUUM main INTO ?", Seq(target.toAbsolutePath.toString)))
    catch
      case error: Exception =>
        try Files.deleteIfExists(target)
        catch case cleanup: Exception => error.addSuppressed(cleanup)
        throw error

  def restore(source: Path): Path =
    require(Files.isRegularFile(source), "Select a NutriTrack backup file")
    require(!Files.isSameFile(source, location), "Choose a backup file other than your current journal")
    connect: connection =>
      execute(connection, "ATTACH DATABASE ? AS archive", Seq(source.toUri.toString + "?mode=ro"))
      try
        require(query(connection, "PRAGMA archive.quick_check")(_.getString(1)) == Vector("ok"),
          "This backup failed its integrity check")
        val version = query(connection, "PRAGMA archive.user_version")(_.getInt(1)).head
        require(version == 1 || version == 2, "This file is not a supported NutriTrack backup")
        val base = Vector("foods" -> s"id, name, name_key, category, $columns",
          "entries" -> s"id, day, meal, food, grams, $columns")
        val extra = Vector("favorites" -> "food_id", "saved_meals" -> "id, name, name_key",
          "saved_portions" -> s"meal_id, position, food, grams, $columns")
        val tables = if version == 2 then base ++ extra else base
        val actual = query(connection, "SELECT name FROM archive.sqlite_schema WHERE type='table'")(_.getString(1)).toSet
        require(tables.forall((table, _) => actual.contains(table)), "The backup is missing journal tables")

        val recovery = location.resolveSibling(s"before-restore-${UUID.randomUUID()}.sqlite")
        backup(recovery)
        inTransaction(connection):
          val deleteOrder = (base ++ extra).reverse
          deleteOrder.foreach((table, _) => execute(connection, s"DELETE FROM main.$table"))
          tables.foreach: (table, fields) =>
            execute(connection, s"INSERT INTO main.$table ($fields) SELECT $fields FROM archive.$table")
          validateRestoredData(connection)
        recovery
      finally execute(connection, "DETACH DATABASE archive")

  private def validateGrams(grams: BigDecimal): Unit =
    require(grams > 0 && grams <= 10000, "Portion must be greater than 0 and at most 10,000 g")

  private def validateMeal(portions: Vector[Portion]): Unit =
    require(portions.nonEmpty, "Choose a meal with at least one portion")
    portions.foreach(portion => validateGrams(portion.grams))

  private def validateRestoredData(connection: Connection): Unit =
    try
      query(connection, "SELECT * FROM main.foods")(readFood)
      query(connection, "SELECT * FROM main.entries")(readEntry).foreach(entry => validateGrams(entry.grams))
      query(connection, "SELECT * FROM main.saved_portions")(readPortion).foreach(portion => validateGrams(portion.grams))
    catch
      case error: (IllegalArgumentException | java.time.DateTimeException) =>
        throw IllegalArgumentException("The backup contains invalid food or journal data", error)

  private def readFood(row: ResultSet): Food =
    Food(row.getLong("id"), row.getString("name"), Category.valueOf(row.getString("category")),
      nutrition(row))

  private def readEntry(row: ResultSet): Entry =
    val portion = readPortion(row)
    Entry(row.getLong("id"), LocalDate.parse(row.getString("day")), Meal.valueOf(row.getString("meal")),
      portion.food, portion.grams, portion.per100g)

  private def readPortion(row: ResultSet): Portion =
    Portion(row.getString("food"), BigDecimal(row.getString("grams")), nutrition(row))

  private def initialize(): Unit =
    transact: connection =>
      val version = query(connection, "PRAGMA user_version")(_.getInt(1)).head
      require(version >= 0 && version <= 2, s"Unsupported journal version: $version")
      if version == 0 then
        execute(connection, s"""CREATE TABLE foods (
          id INTEGER PRIMARY KEY, name TEXT NOT NULL, name_key TEXT NOT NULL UNIQUE,
          category TEXT NOT NULL, $declarations
        )""")
        execute(connection, s"""CREATE TABLE entries (
          id INTEGER PRIMARY KEY, day TEXT NOT NULL, meal TEXT NOT NULL,
          food TEXT NOT NULL, grams TEXT NOT NULL, $declarations
        )""")
        execute(connection, "CREATE INDEX entries_by_day ON entries(day)")
        Using.resource(Source.fromResource("sample-foods.tsv")): source =>
          source.getLines().filter(line => line.nonEmpty && !line.startsWith("#")).foreach: line =>
            val fields = line.split("	", -1)
            insertFood(connection, fields(0), Category.valueOf(fields(1)),
              NutritionData.from(fields.drop(2).map(BigDecimal(_)).toVector))
      if version < 2 then
        execute(connection, """CREATE TABLE favorites (
          food_id INTEGER PRIMARY KEY REFERENCES foods(id) ON DELETE CASCADE
        )""")
        execute(connection, """CREATE TABLE saved_meals (
          id INTEGER PRIMARY KEY, name TEXT NOT NULL, name_key TEXT NOT NULL UNIQUE
        )""")
        execute(connection, s"""CREATE TABLE saved_portions (
          meal_id INTEGER NOT NULL REFERENCES saved_meals(id) ON DELETE CASCADE,
          position INTEGER NOT NULL, food TEXT NOT NULL, grams TEXT NOT NULL, $declarations,
          PRIMARY KEY(meal_id, position)
        )""")
        execute(connection, "PRAGMA user_version = 2")

  private def transact[A](operation: Connection => A): A =
    connect(connection => inTransaction(connection)(operation(connection)))

  private def inTransaction[A](connection: Connection)(operation: => A): A =
    connection.setAutoCommit(false)
    try
      val result = operation
      connection.commit()
      result
    catch
      case error: Exception =>
        try connection.rollback()
        catch case rollback: SQLException => error.addSuppressed(rollback)
        throw error
    finally connection.setAutoCommit(true)

  private def insertFood(connection: Connection, name: String, category: Category, data: NutritionData): Int =
    val values = Seq(name, nameKey(name), category.toString) ++ data.values.map(decimal)
    execute(connection, s"""INSERT INTO foods(name, name_key, category, $columns)
      VALUES (${bindings(values)}) ON CONFLICT(name_key) DO NOTHING""", values)

  private def bindings(values: Seq[Any]): String = values.map(_ => "?").mkString(", ")

  private def nameKey(name: String): String = name.toLowerCase(Locale.ROOT)

  private def decimal(value: BigDecimal): String = value.bigDecimal.toPlainString

  private def nutrition(row: ResultSet): NutritionData =
    NutritionData.from(nutrients.map(name => BigDecimal(row.getString(name))))

  private def connect[A](operation: Connection => A): A =
    Using.resource(DriverManager.getConnection(url)): connection =>
      Using.resource(connection.createStatement()): statement =>
        statement.execute("PRAGMA busy_timeout = 3000")
        statement.execute("PRAGMA foreign_keys = ON")
        statement.execute("PRAGMA trusted_schema = OFF")
      operation(connection)

  private def execute(connection: Connection, sql: String, args: Seq[Any] = Seq.empty): Int =
    Using.resource(connection.prepareStatement(sql)): statement =>
      args.zipWithIndex.foreach((value, index) => statement.setObject(index + 1, value))
      statement.executeUpdate()

  private def query[A](connection: Connection, sql: String, args: Seq[Any] = Seq.empty)
                      (read: ResultSet => A): Vector[A] =
    Using.resource(connection.prepareStatement(sql)): statement =>
      args.zipWithIndex.foreach((value, index) => statement.setObject(index + 1, value))
      Using.resource(statement.executeQuery()): rows =>
        val results = Vector.newBuilder[A]
        while rows.next() do results += read(rows)
        results.result()
