package database

import java.nio.file.{Files, Path}
import java.sql.{Connection, DriverManager, ResultSet, SQLException}
import java.time.LocalDate
import java.util.Locale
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
      val all = query(connection, "SELECT * FROM foods ORDER BY name COLLATE NOCASE, id") { row =>
        Food(row.getLong("id"), row.getString("name"), Category.valueOf(row.getString("category")),
          nutrition(row))
      }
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
    require(grams > 0 && grams <= 10000, "Portion must be greater than 0 and at most 10,000 g")
    connect: connection =>
      val added = execute(connection, s"""
        INSERT INTO entries(day, meal, food, grams, $columns)
        SELECT ?, ?, name, ?, $columns FROM foods WHERE id=?
      """, Seq(day.toString, meal.toString, decimal(grams), foodId))
      if added == 0 then throw IllegalArgumentException("This food is no longer in the catalog")

  def entries(from: LocalDate, through: LocalDate): Vector[Entry] =
    require(!from.isAfter(through), "Start date must be on or before the end date")
    connect: connection =>
      query(connection, "SELECT * FROM entries WHERE day BETWEEN ? AND ? ORDER BY day, id",
        Seq(from.toString, through.toString)) { row =>
        Entry(row.getLong("id"), LocalDate.parse(row.getString("day")),
          Meal.valueOf(row.getString("meal")), row.getString("food"),
          BigDecimal(row.getString("grams")), nutrition(row))
      }

  def removeEntry(id: Long): Unit =
    connect(connection => execute(connection, "DELETE FROM entries WHERE id=?", Seq(id)))
    ()

  private def initialize(): Unit =
    connect: connection =>
      connection.setAutoCommit(false)
      try
        val version = query(connection, "PRAGMA user_version")(_.getInt(1)).head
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
              val fields = line.split("\t", -1)
              insertFood(connection, fields(0), Category.valueOf(fields(1)),
                NutritionData.from(fields.drop(2).map(BigDecimal(_)).toVector))
          execute(connection, "PRAGMA user_version = 1")
        else if version != 1 then
          throw IllegalStateException(s"Unsupported journal version: $version")
        connection.commit()
      catch
        case error: Exception =>
          try connection.rollback()
          catch case rollback: SQLException => error.addSuppressed(rollback)
          throw error

  private def insertFood(connection: Connection, name: String, category: Category, data: NutritionData): Int =
    val values = Seq(name, name.toLowerCase(Locale.ROOT), category.toString) ++ data.values.map(decimal)
    val bindings = values.map(_ => "?").mkString(", ")
    execute(connection, s"""INSERT INTO foods(name, name_key, category, $columns)
      VALUES ($bindings) ON CONFLICT(name_key) DO NOTHING""", values)

  private def decimal(value: BigDecimal): String = value.bigDecimal.toPlainString

  private def nutrition(row: ResultSet): NutritionData =
    NutritionData.from(nutrients.map(name => BigDecimal(row.getString(name))))

  private def connect[A](operation: Connection => A): A =
    Using.resource(DriverManager.getConnection(url)): connection =>
      Using.resource(connection.createStatement())(_.execute("PRAGMA busy_timeout = 3000"))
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
