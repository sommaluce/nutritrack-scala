package models

import java.time.LocalDate

enum Meal(val label: String):
  case Breakfast extends Meal("Breakfast")
  case Lunch extends Meal("Lunch")
  case Dinner extends Meal("Dinner")
  case Snack extends Meal("Snack")
  override def toString: String = label

final case class Entry(id: Long, day: LocalDate, meal: Meal, food: String, grams: BigDecimal,
                       per100g: NutritionData):
  def nutrition: NutritionData = per100g.forPortion(grams)

object Entry:
  def total(entries: Iterable[Entry]): NutritionData =
    entries.iterator.map(_.nutrition).foldLeft(NutritionData.zero)(_ + _)

object Input:
  def amount(text: String, label: String, optional: Boolean = false): BigDecimal =
    val value = text.strip()
    if value.isEmpty && optional then BigDecimal(0)
    else if value.matches("[0-9]{1,6}([.][0-9]{1,3})?") then BigDecimal(value)
    else throw IllegalArgumentException(s"$label needs a non-negative number with up to three decimal places")
