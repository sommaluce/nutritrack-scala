package models

case class MealItem(food: Food, portionGrams: Double) {
  def getNutrition: NutritionData = food.getNutritionInfo(portionGrams)
}

class Meal(val name: String, val items: List[MealItem] = List.empty) {
  def addItem(food: Food, portionGrams: Double): Meal = {
    
    new Meal(name, items :+ MealItem(food, portionGrams))
  }

  def getTotalNutrition: NutritionData = {
    items.map(_.getNutrition).foldLeft(NutritionData(0, 0, 0, 0, 0, 0, 0)) { (acc, nutrition) =>
      acc.add(nutrition)
    }
  }

  def getTotalCalories: Double = getTotalNutrition.calories

  def getHealthScore: Double = {
    if (items.isEmpty) 0.0
      
    else items.map(item => item.food.getHealthScore * item.portionGrams / 100.0).sum / items.length
  }
}