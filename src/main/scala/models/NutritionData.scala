package models

final case class NutritionData(
    calories: BigDecimal,
    protein: BigDecimal,
    carbs: BigDecimal,
    fat: BigDecimal,
    fiber: BigDecimal,
    sugar: BigDecimal,
    sodium: BigDecimal
):
  def values: Vector[BigDecimal] = Vector(calories, protein, carbs, fat, fiber, sugar, sodium)

  def forPortion(grams: BigDecimal): NutritionData =
    NutritionData.from(values.map(_ * grams / 100))

  def +(other: NutritionData): NutritionData =
    NutritionData.from(values.zip(other.values).map((a, b) => a + b))

object NutritionData:
  val labels: Vector[String] = Vector("Energy (kcal)", "Protein (g)", "Carbs (g)", "Fat (g)",
    "Fiber (g)", "Sugar (g)", "Sodium (mg)")
  val zero: NutritionData = NutritionData(0, 0, 0, 0, 0, 0, 0)

  def from(values: Vector[BigDecimal]): NutritionData =
    require(values.size == labels.size, "Expected seven nutrient values")
    NutritionData(values(0), values(1), values(2), values(3), values(4), values(5), values(6))
