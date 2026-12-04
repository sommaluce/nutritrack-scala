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
  def portion: Portion = Portion(food, grams, per100g)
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

final case class Portion(food: String, grams: BigDecimal, per100g: NutritionData)

final case class SavedMeal(id: Long, name: String):
  override def toString: String = name

final case class DaySummary(day: LocalDate, count: Int, nutrition: NutritionData)

final case class JournalReport(days: Vector[DaySummary]):
  def loggedDays: Int = days.count(_.count > 0)

  def dailyAverage: Option[NutritionData] =
    Option.when(loggedDays > 0)(
      NutritionData.from(days.iterator.map(_.nutrition).foldLeft(NutritionData.zero)(_ + _)
        .values.map(_ / loggedDays))
    )

object JournalReport:
  def endingOn(end: LocalDate, entries: Vector[Entry]): JournalReport =
    val byDay = entries.groupBy(_.day)
    JournalReport(Vector.tabulate(7): index =>
      val date = end.minusDays(6 - index)
      val portions = byDay.getOrElse(date, Vector.empty)
      DaySummary(date, portions.size, Entry.total(portions))
    )
