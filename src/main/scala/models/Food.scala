package models

//for searchable functionality
trait Searchable[T] {
  def search(items: List[T], criteria: String): List[T]
  def filter(items: List[T], predicate: T => Boolean): List[T] = items.filter(predicate)
}

abstract class Food(val name: String, val category: String, val nutritionPer100g: NutritionData) {
  def getId: String = s"${category.toLowerCase}-${name.toLowerCase.replace(" ", "-")}"


  def getDescription: String

  def getNutritionInfo(portionGrams: Double = 100.0): NutritionData = {
    nutritionPer100g.multiply(portionGrams / 100.0)
  }
  def getHealthScore: Double = {
    val n = nutritionPer100g
    // Simple health score calculation
    (n.protein * 2 + n.fiber * 3 - n.sugar * 0.5 - n.sodium * 0.001).max(0.0)
  }

  override def toString: String = s"$name ($category)"
}
