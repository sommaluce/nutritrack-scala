package models

import java.util.Locale

enum Category(val label: String):
  case Vegetable extends Category("Vegetable")
  case Fruit extends Category("Fruit")
  case Grain extends Category("Grain")
  case Protein extends Category("Protein")
  case Other extends Category("Other")
  override def toString: String = label

final case class Food(id: Long, name: String, category: Category, per100g: NutritionData):
  override def toString: String = name

final case class FoodFilter(text: String = "", category: Option[Category] = None,
                            minCalories: Option[BigDecimal] = None, maxCalories: Option[BigDecimal] = None):
  require((for min <- minCalories; max <- maxCalories yield min <= max).getOrElse(true),
    "Minimum calories must be at most the maximum")

  def matches(food: Food): Boolean =
    val query = text.strip().toLowerCase(Locale.ROOT)
    food.name.toLowerCase(Locale.ROOT).contains(query) &&
      category.forall(_ == food.category) &&
      minCalories.forall(_ <= food.per100g.calories) &&
      maxCalories.forall(_ >= food.per100g.calories)
