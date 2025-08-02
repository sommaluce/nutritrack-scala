package models

// g(gram) , mg(milligram)
case class NutritionData(
                          calories: Double,
                          protein: Double,      // g
                          carbs: Double,        // g
                          fat: Double,          // g
                          fiber: Double,        // g
                          sugar: Double,        // g
                          sodium: Double,       // mg
                          vitamins: Map[String, Double] = Map.empty
                        ){
  def multiply(factor: Double): NutritionData = {
    NutritionData(
      calories * factor,
      protein * factor,
      carbs * factor,
      fat * factor,
      fiber * factor,
      sugar * factor,
      sodium * factor,
      vitamins.map((k, v) => k -> v * factor)
    )
  }
  def add(other: NutritionData): NutritionData = {
    NutritionData(
      calories + other.calories,
      protein + other.protein,
      carbs + other.carbs,
      fat + other.fat,
      fiber + other.fiber,
      sugar + other.sugar,
      sodium + other.sodium,
      (vitamins.keySet ++ other.vitamins.keySet).map { key =>
        key -> (vitamins.getOrElse(key, 0.0) + other.vitamins.getOrElse(key, 0.0))
      }.toMap
    )
  }

  //format and return a readable string
  override def toString: String = {
    val calStr = "%.1f".format(calories)
    val protStr = "%.1f".format(protein)
    val carbStr = "%.1f".format(carbs)

    s"Calories: $calStr, Protein: $protStr g, Carbs: $carbStr g"
  }
}