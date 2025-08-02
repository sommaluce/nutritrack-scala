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

class Vegetable(name: String, nutritionPer100g: NutritionData, val isOrganic: Boolean = false)
  extends Food(name, "Vegetable", nutritionPer100g) {

  override def getDescription: String = {
    val organicText = if (isOrganic) "Organic " else ""
    s"${organicText}vegetable rich in vitamins and minerals"
  }
  
  override def getHealthScore: Double = {
    val baseScore = super.getHealthScore
    if (isOrganic) baseScore * 1.2 else baseScore
  }
}

class Fruit(name: String, nutritionPer100g: NutritionData, val season: String)
  extends Food(name, "Fruit", nutritionPer100g) {

  override def getDescription: String = s"Fresh fruit, best in $season season"

  override def getHealthScore: Double = {
    val baseScore = super.getHealthScore
    // Fruits get bonus for vitamins
    baseScore + nutritionPer100g.vitamins.values.sum * 0.1
  }
}

class Grain(name: String, nutritionPer100g: NutritionData, val isWhole: Boolean = true)
  extends Food(name, "Grain", nutritionPer100g) {

  override def getDescription: String = {
    val grainType = if (isWhole) "Whole grain" else "Refined grain"
    s"$grainType providing energy and carbohydrates"
  }

  override def getHealthScore: Double = {
    val baseScore = super.getHealthScore
    if (isWhole) baseScore * 1.5 else baseScore * 0.8
  }
}

class Protein(name: String, nutritionPer100g: NutritionData, val source: String)
  extends Food(name, "Protein", nutritionPer100g) {

  override def getDescription: String = s"$source protein source for muscle building"

  override def getHealthScore: Double = {
    val baseScore = super.getHealthScore
    // Bonus for high protein content
    baseScore + nutritionPer100g.protein * 0.5
  }
}

//help creates different types of food
object Food {
  def apply(foodType: String, name: String, nutrition: NutritionData, extras: Map[String, Any] = Map.empty): Food = {
    foodType.toLowerCase match {
      case "vegetable" => new Vegetable(name, nutrition, extras.getOrElse("isOrganic", false).asInstanceOf[Boolean])
      case "fruit" => new Fruit(name, nutrition, extras.getOrElse("season", "All").asInstanceOf[String])
      case "grain" => new Grain(name, nutrition, extras.getOrElse("isWhole", true).asInstanceOf[Boolean])
      case "protein" => new Protein(name, nutrition, extras.getOrElse("source", "Unknown").asInstanceOf[String])
      case _ => new Vegetable(name, nutrition) // Default fallback
    }
  }

  // factory method for a quick way to create a food item (name, category)
  def createSimple(name: String, category: String, calories: Double, protein: Double): Food = {
    val nutrition = NutritionData(calories, protein, 0, 0, 0, 0, 0)
    apply(category, name, nutrition)
  }
}