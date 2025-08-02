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
                        )