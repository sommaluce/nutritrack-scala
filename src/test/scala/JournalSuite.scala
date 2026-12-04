import database.FoodDatabase
import models.*
import java.nio.file.{Files, Path}
import java.time.LocalDate
import scala.util.Using

class JournalSuite extends munit.FunSuite:
  private val day = LocalDate.of(2025, 8, 12)

  test("fractional portions and daily sums preserve decimal precision"):
    val data = NutritionData(52, 0.3, 14, 0.2, 2.4, 10.4, 1)
    val entries = Vector(Entry(1, day, Meal.Breakfast, "Apple", 125.5, data),
      Entry(2, day, Meal.Lunch, "Apple", 24.5, data))
    assertEquals(Entry.total(entries).calories, BigDecimal("78"))
    assertEquals(Entry.total(entries).protein, BigDecimal("0.45"))

  test("search combines text, category and inclusive calorie limits"):
    withJournal: path =>
      val store = new FoodDatabase(path)
      val results = store.foods(FoodFilter("  APP  ", Some(Category.Fruit), Some(52), Some(52)))
      assertEquals(results.map(_.name), Vector("Apple"))
      assertEquals(store.foods(FoodFilter("apple", Some(Category.Protein))), Vector.empty[Food])
      intercept[IllegalArgumentException](FoodFilter(minCalories = Some(80), maxCalories = Some(20)))

  test("custom foods and journal entries survive reopening"):
    withJournal: path =>
      val store = new FoodDatabase(path)
      store.addFood("Example food", Category.Other, NutritionData(101.5, 8, 12, 1, 2, 2, 7))
      val food = store.foods(FoodFilter("example")).head
      store.log(day, Meal.Dinner, food.id, 50)
      val reopened = new FoodDatabase(path)
      assertEquals(reopened.foods(FoodFilter("example")).head.id, food.id)
      val entry = reopened.entries(day, day).head
      assertEquals(entry.meal, Meal.Dinner)
      assertEquals(entry.nutrition.calories, BigDecimal("50.75"))

  test("removing a catalog food preserves historical portions and blocks new logs"):
    withJournal: path =>
      val store = new FoodDatabase(path)
      val apple = store.foods(FoodFilter("Apple")).head
      store.log(day, Meal.Snack, apple.id, 150)
      store.removeFood(apple.id)
      intercept[IllegalArgumentException](store.log(day, Meal.Snack, apple.id, 50))
      val entry = new FoodDatabase(path).entries(day, day).head
      assertEquals(entry.food, "Apple")
      assertEquals(entry.nutrition.calories, BigDecimal(78))

  test("date range is inclusive and removing a journal entry updates its day only"):
    withJournal: path =>
      val store = new FoodDatabase(path)
      val food = store.foods().head
      store.log(day.minusDays(7), Meal.Breakfast, food.id, 100)
      store.log(day.minusDays(6), Meal.Lunch, food.id, 50)
      store.log(day, Meal.Dinner, food.id, 25)
      val week = store.entries(day.minusDays(6), day)
      assertEquals(week.map(_.day), Vector(day.minusDays(6), day))
      store.removeEntry(week.last.id)
      assertEquals(store.entries(day, day), Vector.empty[Entry])
      assertEquals(store.entries(day.minusDays(6), day).size, 1)

  test("rejects invalid numbers, duplicate names and non-positive portions"):
    withJournal: path =>
      val store = new FoodDatabase(path)
      intercept[IllegalArgumentException](Input.amount("NaN", "Portion"))
      intercept[IllegalArgumentException](Input.amount("2e3", "Portion"))
      intercept[IllegalArgumentException](Input.amount("-5", "Portion"))
      intercept[IllegalArgumentException](store.addFood("  aPPle ", Category.Other, NutritionData.zero))
      intercept[IllegalArgumentException](store.log(day, Meal.Lunch, store.foods().head.id, 0))

  test("sample foods seed an empty database once"):
    withJournal: path =>
      val store = new FoodDatabase(path)
      assertEquals(store.foods().size, 12)
      store.foods().foreach(food => store.removeFood(food.id))
      assertEquals(new FoodDatabase(path).foods(), Vector.empty[Food])

  test("editing moves an existing entry and keeps its food snapshot"):
    withJournal: path =>
      val store = new FoodDatabase(path)
      val apple = store.foods(FoodFilter("Apple")).head
      store.log(day, Meal.Breakfast, apple.id, 150)
      val entry = store.entries(day, day).head
      store.removeFood(apple.id)
      store.editEntry(entry.id, day.plusDays(1), Meal.Dinner, 120)
      assertEquals(store.entries(day, day), Vector.empty[Entry])
      val moved = store.entries(day.plusDays(1), day.plusDays(1)).head
      assertEquals(moved.id, entry.id)
      assertEquals(moved.meal, Meal.Dinner)
      assertEquals(moved.nutrition.calories, BigDecimal("62.4"))
      intercept[IllegalArgumentException](store.editEntry(entry.id, day, Meal.Snack, 0))

  test("saved and copied portions can be logged after the source food is removed"):
    withJournal: path =>
      val store = new FoodDatabase(path)
      val apple = store.foods(FoodFilter("Apple")).head
      store.log(day, Meal.Breakfast, apple.id, 150)
      val portion = store.entries(day, day).head.portion
      store.saveMeal("My breakfast", Vector(portion))
      intercept[IllegalArgumentException](store.saveMeal(" my breakfast ", Vector(portion)))
      store.removeFood(apple.id)
      val reopened = new FoodDatabase(path)
      val saved = reopened.savedMeals.head
      val edited = reopened.savedPortions(saved).map(_.copy(grams = 120))
      val next = day.plusDays(1)
      intercept[IllegalArgumentException](reopened.logMeal(next, Meal.Lunch,
        edited :+ portion.copy(grams = 0)))
      assertEquals(reopened.entries(next, next), Vector.empty[Entry])
      reopened.logMeal(next, Meal.Lunch, edited)
      assertEquals(reopened.entries(next, next).head.nutrition.calories, BigDecimal("62.4"))
      reopened.removeSavedMeal(saved)
      assertEquals(reopened.savedPortions(saved), Vector.empty[Portion])

  test("favorites persist, and frequent foods rank by recorded usage"):
    withJournal: path =>
      val store = new FoodDatabase(path)
      val apple = store.foods(FoodFilter("Apple")).head
      val lentils = store.foods(FoodFilter("Lentils")).head
      store.setFavorite(lentils.id, true)
      store.log(day, Meal.Snack, apple.id, 100)
      store.log(day.plusDays(1), Meal.Snack, apple.id, 50)
      store.log(day.plusDays(2), Meal.Dinner, lentils.id, 100)
      val reopened = new FoodDatabase(path)
      assertEquals(reopened.favoriteIds, Set(lentils.id))
      assertEquals(reopened.frequentFoodNames, Vector("apple", "lentils"))
      assertEquals(reopened.recentFoodNames, Vector("lentils", "apple"))
      reopened.removeFood(lentils.id)
      assertEquals(reopened.favoriteIds, Set.empty[Long])

  test("weekly averages distinguish an empty day from a logged zero"):
    val apple = NutritionData(52, 1, 14, 0, 0, 0, 0)
    val entries = Vector(Entry(1, day, Meal.Snack, "Apple", 100, apple),
      Entry(2, day.minusDays(1), Meal.Breakfast, "Water", 100, NutritionData.zero),
      Entry(3, day.minusDays(7), Meal.Snack, "Apple", 100, apple))
    val report = JournalReport.endingOn(day, entries)
    assertEquals(report.loggedDays, 2)
    assertEquals(report.days.map(_.count), Vector(0, 0, 0, 0, 0, 1, 1))
    assertEquals(report.dailyAverage.get.calories, BigDecimal(26))
    assertEquals(report.dailyAverage.get.protein, BigDecimal("0.5"))
    assertEquals(JournalReport.endingOn(day, Vector.empty).dailyAverage, None)

  test("CSV includes scaled nutrients, escapes text, and rejects overwriting files"):
    withJournal: path =>
      val store = new FoodDatabase(path)
      val target = path.resolveSibling("export.csv")
      val label = "=Item, \"test\""
      store.logMeal(day, Meal.Lunch, Vector(Portion(label, 50, NutritionData(100, 2, 0, 0, 0, 0, 0))))
      store.exportCsv(target)
      val csv = Files.readString(target)
      assert(csv.startsWith("date,meal,food,grams,kcal"))
      assert(csv.contains("\"'=Item, \"\"test\"\"\""))
      assert(csv.contains("\"50\",\"50\",\"1\""))
      intercept[java.nio.file.FileAlreadyExistsException](store.exportCsv(target))

  test("backup and restore preserve all journal data and produce a recovery copy"):
    withJournal: path =>
      val store = new FoodDatabase(path)
      val apple = store.foods(FoodFilter("Apple")).head
      store.log(day, Meal.Snack, apple.id, 100)
      store.setFavorite(apple.id, true)
      store.saveMeal("Apple snack", store.entries(day, day).map(_.portion))
      val backup = path.resolveSibling("journal copy.sqlite")
      store.backup(backup)
      intercept[java.nio.file.FileAlreadyExistsException](store.backup(backup))
      store.editEntry(store.entries(day, day).head.id, day, Meal.Dinner, 210)
      store.setFavorite(apple.id, false)
      val recovery = store.restore(backup)
      assertEquals(store.entries(day, day).head.grams, BigDecimal(100))
      assertEquals(store.favoriteIds, Set(apple.id))
      assertEquals(store.savedMeals.map(_.name), Vector("Apple snack"))
      assertEquals(new FoodDatabase(recovery).entries(day, day).head.grams, BigDecimal(210))
      val invalid = path.resolveSibling("invalid.sqlite")
      Files.writeString(invalid, "Not a database")
      intercept[java.sql.SQLException](store.restore(invalid))
      assertEquals(store.entries(day, day).head.grams, BigDecimal(100))
      Using.resource(java.sql.DriverManager.getConnection(s"jdbc:sqlite:$backup")): connection =>
        Using.resource(connection.createStatement())(_.execute("UPDATE entries SET meal = 'unknown'"))
      intercept[IllegalArgumentException](store.restore(backup))
      assertEquals(store.entries(day, day).head.grams, BigDecimal(100))
      assertEquals(store.savedMeals.map(_.name), Vector("Apple snack"))

  test("opening or restoring a version 1 journal keeps entries and does not reseed foods"):
    withJournal: path =>
      val first = new FoodDatabase(path)
      val apple = first.foods(FoodFilter("Apple")).head
      first.log(day, Meal.Breakfast, apple.id, 130)
      first.removeFood(apple.id)
      val legacy = path.resolveSibling("legacy.sqlite")
      first.backup(legacy)
      for file <- Seq(path, legacy) do
        Using.resource(java.sql.DriverManager.getConnection(s"jdbc:sqlite:$file")): connection =>
          Using.resource(connection.createStatement()): statement =>
            statement.execute("DROP TABLE saved_portions")
            statement.execute("DROP TABLE saved_meals")
            statement.execute("DROP TABLE favorites")
            statement.execute("PRAGMA user_version = 1")
      val migrated = new FoodDatabase(path)
      assertEquals(migrated.foods(FoodFilter("Apple")), Vector.empty[Food])
      assertEquals(migrated.entries(day, day).head.grams, BigDecimal(130))
      migrated.saveMeal("Breakfast", migrated.entries(day, day).map(_.portion))
      migrated.restore(legacy)
      assertEquals(migrated.savedMeals, Vector.empty[SavedMeal])
      assertEquals(migrated.entries(day, day).head.grams, BigDecimal(130))

  private def withJournal(test: Path => Unit): Unit =
    val dir = Files.createTempDirectory("nutritrack-test-")
    try test(dir.resolve("journal.sqlite"))
    finally
      Using.resource(Files.list(dir))(_.forEach(path => Files.deleteIfExists(path)))
      Files.deleteIfExists(dir)
