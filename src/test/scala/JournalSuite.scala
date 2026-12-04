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

  private def withJournal(test: Path => Unit): Unit =
    val dir = Files.createTempDirectory("nutritrack-test-")
    try test(dir.resolve("journal.sqlite"))
    finally
      Using.resource(Files.list(dir))(_.forEach(path => Files.deleteIfExists(path)))
      Files.deleteIfExists(dir)
