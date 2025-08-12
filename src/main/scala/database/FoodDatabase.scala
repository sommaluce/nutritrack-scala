package database
import models.*
import scala.collection.mutable


class Database[T](val name: String) {
  private val items = mutable.ListBuffer[T]()

  def add(item: T): Unit = items += item
  def remove(item: T): Boolean = items.remove(items.indexOf(item)) != null
  def getAll: List[T] = items.toList
  def size: Int = items.size
  def clear(): Unit = items.clear()
}

class FoodDatabase extends Database[Food]("Food Database") with Searchable[Food] {

  def search(items: List[Food], criteria: String): List[Food] = {
    val searchTerm = criteria.toLowerCase
    items.filter { food =>
      food.name.toLowerCase.contains(searchTerm) ||
        food.category.toLowerCase.contains(searchTerm) ||
        food.getDescription.toLowerCase.contains(searchTerm)
    }
  }

  def searchByName(name: String): List[Food] = search(getAll, name)

  def searchByCategory(category: String): List[Food] =
    filter(getAll, _.category.toLowerCase == category.toLowerCase)

  def searchByCalories(minCal: Double, maxCal: Double): List[Food] =
    filter(getAll, food => {
      val cal = food.nutritionPer100g.calories
      cal >= minCal && cal <= maxCal
    })

  def getTopHealthiest(count: Int = 10): List[Food] =
    getAll.sortBy(-_.getHealthScore).take(count)

  // Chatgpt assisted with creating sample data
  def initializeWithSampleData(): Unit = {
    clear()

    // Sample vegetables
    add(new Vegetable("Spinach", NutritionData(23, 2.9, 3.6, 0.4, 2.2, 0.4, 79,
      Map("Vitamin A" -> 469.0, "Vitamin C" -> 28.1)), true))
    add(new Vegetable("Broccoli", NutritionData(34, 2.8, 7.0, 0.4, 2.6, 1.5, 33,
      Map("Vitamin C" -> 89.2, "Vitamin K" -> 101.6))))
    add(new Vegetable("Carrots", NutritionData(41, 0.9, 9.6, 0.2, 2.8, 4.7, 69,
      Map("Vitamin A" -> 835.0, "Beta-carotene" -> 8285.0))))

    // Fruit samples
    add(new Fruit("Apple", NutritionData(52, 0.3, 14.0, 0.2, 2.4, 10.4, 1,
      Map("Vitamin C" -> 4.6)), "Fall"))
    add(new Fruit("Banana", NutritionData(89, 1.1, 23.0, 0.3, 2.6, 12.2, 1,
      Map("Potassium" -> 358.0, "Vitamin B6" -> 0.4)), "All"))
    add(new Fruit("Orange", NutritionData(47, 0.9, 12.0, 0.1, 2.4, 9.4, 0,
      Map("Vitamin C" -> 53.2)), "Winter"))

    // Grain samples
    add(new Grain("Brown Rice", NutritionData(123, 2.6, 23.0, 0.9, 1.8, 0.4, 5), true))
    add(new Grain("Quinoa", NutritionData(120, 4.4, 22.0, 1.9, 2.8, 0.9, 7), true))
    add(new Grain("White Bread", NutritionData(265, 9.0, 49.0, 3.2, 2.7, 5.7, 681), false))

    // Protein samples
    add(new Protein("Chicken Breast", NutritionData(165, 31.0, 0, 3.6, 0, 0, 74), "Poultry"))
    add(new Protein("Salmon", NutritionData(208, 20.0, 0, 12.4, 0, 0, 59), "Fish"))
    add(new Protein("Lentils", NutritionData(116, 9.0, 20.0, 0.4, 7.9, 1.8, 238), "Legume"))
  }
}