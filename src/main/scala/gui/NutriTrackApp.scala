package gui

import database.FoodDatabase
import models.*
import java.nio.file.Path
import java.sql.SQLException
import java.time.LocalDate
import scala.math.BigDecimal.RoundingMode
import scalafx.Includes.*
import scalafx.application.JFXApp3
import scalafx.collections.ObservableBuffer
import scalafx.geometry.{Pos, VPos}
import scalafx.scene.{Node, Scene}
import scalafx.scene.control.*
import scalafx.scene.layout.*

object NutriTrackApp extends JFXApp3:
  override def start(): Unit =
    val path = Path.of(sys.props.getOrElse("nutritrack.db",
      Path.of(sys.props("user.home"), ".nutritrack", "journal.sqlite").toString))
    try
      val screen = new NutriTrackScreen(new FoodDatabase(path))
      stage = new JFXApp3.PrimaryStage:
        title = "NutriTrack"
        minWidth = 820
        minHeight = 610
        width = 1090
        height = 820
        scene = new Scene:
          stylesheets += getClass.getResource("/nutritrack.css").toExternalForm
          root = screen.root
    catch
      case error: Exception =>
        val alert = new Alert(Alert.AlertType.Error):
          title = "NutriTrack could not open"
          headerText = "Your nutrition journal is unavailable."
          contentText = s"$path\n${Option(error.getMessage).getOrElse(error.getClass.getSimpleName)}"
        alert.showAndWait()

private final class NutriTrackScreen(store: FoodDatabase):
  private val day = new DatePicker(LocalDate.now()):
    editable = false
  private val journalStatus = caption("")
  private val catalogStatus = caption("")
  private val journal = new ListView[String]:
    id = "journal-entries"
    accessibleText = "Logged foods"
  private var visibleEntries = Vector.empty[Entry]
  private val totals = new FlowPane(0, 8):
    styleClass += "metric-strip"
  private val week = new VBox(10)
  private val foods = new ListView[Food]:
    id = "catalog-foods"
    accessibleText = "Food catalog results"
  private val foodDetails = caption("Select a food to see nutrition per 100 g.")
  private val foodChoice = new ComboBox[Food]()
  private val query = field("Search by food name")
  private val category = new ComboBox[String]:
    items = ObservableBuffer.from("All categories" +: Category.values.toVector.map(_.label))
    selectionModel().selectFirst()
  private val minCalories = field("Min kcal")
  private val maxCalories = field("Max kcal")
  private var calorieBounds: (Option[BigDecimal], Option[BigDecimal]) = (None, None)
  private val removeEntry = button("Remove entry", false)(deleteEntry())
  private val removeFood = button("Remove food", false)(deleteFood())

  val root: BorderPane =
    val tabPane = new TabPane:
      tabClosingPolicy = TabPane.TabClosingPolicy.Unavailable
      tabs = Seq(tab("Daily journal", journalPage()), tab("Food catalog", catalogPage()),
        tab("7-day report", reportPage()))
    val title = new VBox(styled("NutriTrack", "brand"))
    title.styleClass += "masthead"
    new BorderPane:
      top = title
      center = tabPane
      styleClass += "shell"

  day.value.onChange((_, _, _) => guard(journalStatus)(refreshJournal()))
  journal.selectionModel().selectedIndex.onChange((_, _, index) =>
    removeEntry.disable = index.intValue < 0)
  foods.selectionModel().selectedItem.onChange((_, _, food) =>
    removeFood.disable = food == null
    foodDetails.text = Option(food).fold("Select a food to see nutrition per 100 g.")(f =>
      NutritionData.labels.zip(f.per100g.values).map((label, value) => s"$label  ${number(value)}").mkString("   ·   ")))
  query.text.onChange((_, _, _) => guard(catalogStatus)(refreshCatalog()))
  category.value.onChange((_, _, _) => guard(catalogStatus)(refreshCatalog()))
  removeEntry.disable = true
  removeFood.disable = true
  refreshFoods()
  refreshJournal()

  private def journalPage(): Node =
    val dateControls = row(
      button("‹", false)(day.value = selectedDay.minusDays(1)), day,
      button("›", false)(day.value = selectedDay.plusDays(1)),
      button("Today", false)(day.value = LocalDate.now()))
    val meal = new ComboBox[Meal]:
      items = ObservableBuffer.from(Meal.values)
      selectionModel().select(Meal.Breakfast)
    val grams = field("e.g. 150")
    grams.prefColumnCount = 7
    foodChoice.prefWidth = 232
    val add = button("Log food"):
      guard(journalStatus):
        val food = Option(foodChoice.value.value).getOrElse(throw IllegalArgumentException("Select a food"))
        store.log(selectedDay, meal.value.value, food.id, Input.amount(grams.text.value, "Portion"))
        grams.clear()
        refreshJournal()
        journalStatus.text = s"Logged ${food.name}."
    val entryForm = new FlowPane(9, 9):
      children = Seq(labeled("Food", foodChoice), labeled("Meal", meal), labeled("Portion (g)", grams), add)
      alignment = Pos.BottomLeft
      rowValignment = VPos.Bottom
    val entries = new VBox(9, row(styled("Logged foods", "heading"), spacer(), removeEntry), journal):
      styleClass += "panel"
    VBox.setVgrow(journal, Priority.Always)
    val pane = new VBox(14, row(styled("Daily journal", "heading"), spacer(), dateControls),
      totals, panel("Log a portion", entryForm, journalStatus), entries):
      styleClass += "page"
    VBox.setVgrow(entries, Priority.Always)
    pane

  private def catalogPage(): Node =
    val filters = new FlowPane(8, 8):
      children = Seq(query, category, minCalories, maxCalories,
        button("Apply range", false)(guard(catalogStatus)(applyCalorieRange())))
    query.prefColumnCount = 13
    minCalories.prefColumnCount = 5
    maxCalories.prefColumnCount = 5
    val browse = panel("Food catalog", filters, foods, foodDetails, removeFood)
    VBox.setVgrow(foods, Priority.Always)
    val title = field("e.g. Greek yogurt")
    val kind = new ComboBox[Category]:
      items = ObservableBuffer.from(Category.values)
      selectionModel().select(Category.Other)
    val nutrients = NutritionData.labels.map(label => label -> field("0"))
    val grid = new GridPane:
      hgap = 10
      vgap = 8
      add(labeled("Food name", title), 0, 0)
      add(labeled("Category", kind), 1, 0)
    nutrients.zipWithIndex.foreach: (pair, index) =>
      val (label, input) = pair
      input.prefColumnCount = 8
      grid.add(labeled(label, input), index % 2, 1 + index / 2)
    val save = button("Add to catalog"):
      guard(catalogStatus):
        val data = nutrients.zipWithIndex.map((pair, index) =>
          Input.amount(pair._2.text.value, pair._1, optional = index != 0))
        store.addFood(title.text.value, kind.value.value, NutritionData.from(data))
        title.clear()
        nutrients.foreach(_._2.clear())
        refreshFoods()
        catalogStatus.text = "Food saved."
    val form = panel("Add food per 100 g", grid, save, catalogStatus)
    form.prefWidth = 330
    val pane = new HBox(14, browse, form):
      styleClass += "page"
    HBox.setHgrow(browse, Priority.Always)
    pane

  private def reportPage(): Node =
    val content = new VBox(14, styled("7-day report", "heading"),
      caption("Energy and portions logged for the seven days ending on the journal date."), week):
      styleClass += "page"
    content

  private def selectedDay: LocalDate = Option(day.value.value).getOrElse(LocalDate.now())

  private def refreshJournal(): Unit =
    val end = selectedDay
    val start = end.minusDays(6)
    val recent = store.entries(start, end)
    visibleEntries = recent.filter(_.day == end).sortBy(entry => (entry.meal.ordinal, entry.id))
    journal.items = ObservableBuffer.from(visibleEntries.map(entry =>
      s"${entry.meal.label}    ${entry.food}  ·  ${number(entry.grams)} g  ·  ${number(entry.nutrition.calories)} kcal"))
    journal.placeholder = caption("No foods logged on this date.")
    val data = Entry.total(visibleEntries)
    totals.children = NutritionData.labels.zip(data.values).map: (label, value) =>
      val metric = new VBox(3, caption(label), styled(number(value), "metric-value")):
        styleClass += "metric"
      metric.delegate.prefWidthProperty().bind(totals.delegate.widthProperty()
        .subtract(14).divide(NutritionData.labels.size))
      metric
    val byDate = recent.groupBy(_.day)
    val summaries = Vector.tabulate(7): offset =>
      val date = start.plusDays(offset.toLong)
      val entries = byDate.getOrElse(date, Vector.empty)
      (date, entries.size, Entry.total(entries).calories)
    val max = summaries.map(_._3).max.max(BigDecimal(1))
    week.children = summaries.map: (date, count, energy) =>
      val bar = new ProgressBar:
        progress = (energy / max).toDouble
        maxWidth = Double.MaxValue
      HBox.setHgrow(bar, Priority.Always)
      val countLabel = if count == 1 then "entry" else "entries"
      val amount = styled(s"${number(energy)} kcal  ·  $count $countLabel", "report-value")
      amount.minWidth = 158
      val dateLabel = styled(date.toString, "report-date")
      dateLabel.minWidth = 103
      val item = row(dateLabel, bar, amount)
      item.styleClass += "report-row"
      item

  private def applyCalorieRange(): Unit =
    def bound(input: TextField, label: String): Option[BigDecimal] =
      Option(input.text.value).filterNot(_.isBlank).map(Input.amount(_, label))
    val candidate = FoodFilter(minCalories = bound(minCalories, "Minimum kcal"),
      maxCalories = bound(maxCalories, "Maximum kcal"))
    calorieBounds = (candidate.minCalories, candidate.maxCalories)
    refreshCatalog()

  private def refreshCatalog(): Unit =
    val kind = Category.values.find(_.label == category.value.value)
    val filter = FoodFilter(query.text.value, kind, calorieBounds._1, calorieBounds._2)
    foods.items = ObservableBuffer.from(store.foods(filter))
    foods.placeholder = caption("No foods match the filters.")
    catalogStatus.text = ""

  private def refreshFoods(): Unit =
    val selected = Option(foodChoice.value.value).map(_.id)
    val available = store.foods()
    foodChoice.items = ObservableBuffer.from(available)
    foodChoice.value = available.find(food => selected.contains(food.id)).orElse(available.headOption).orNull
    refreshCatalog()

  private def deleteEntry(): Unit = guard(journalStatus):
    visibleEntries.lift(journal.selectionModel().selectedIndex.value).foreach: entry =>
      store.removeEntry(entry.id)
      refreshJournal()
      journalStatus.text = "Entry removed."

  private def deleteFood(): Unit = guard(catalogStatus):
    Option(foods.selectionModel().selectedItem.value).foreach: food =>
      val confirm = new Alert(Alert.AlertType.Confirmation):
        title = "Remove food"
        headerText = s"Remove ${food.name} from the catalog?"
        contentText = "Previous journal entries keep their saved nutrition."
      if confirm.showAndWait().contains(ButtonType.OK) then
        store.removeFood(food.id)
        refreshFoods()
        catalogStatus.text = "Food removed."

  private def guard(status: Label)(action: => Unit): Unit =
    try action
    catch
      case error: IllegalArgumentException => status.text = error.getMessage.stripPrefix("requirement failed: ")
      case _: SQLException => status.text = "The journal could not be read or written. Try again."

  private def number(value: BigDecimal): String =
    value.setScale(1, RoundingMode.HALF_UP).bigDecimal.stripTrailingZeros().toPlainString

  private def field(hint: String): TextField = new TextField:
    promptText = hint

  private def styled(text: String, css: String): Label = new Label(text):
    styleClass += css
    wrapText = true

  private def caption(text: String): Label = styled(text, "caption")

  private def button(text: String, primary: Boolean = true)(action: => Unit): Button =
    val control = new Button(text):
      onAction = _ => action
    if primary then control.styleClass += "primary"
    control

  private def labeled(text: String, input: Control): VBox =
    val label = caption(text)
    label.labelFor = input
    new VBox(4, label, input)

  private def row(nodes: Node*): HBox = new HBox(8, nodes*):
    alignment = Pos.CenterLeft

  private def spacer(): Region =
    val gap = new Region()
    HBox.setHgrow(gap, Priority.Always)
    gap

  private def panel(title: String, nodes: Node*): VBox =
    val box = new VBox(10, (styled(title, "heading") +: nodes)*):
      styleClass += "panel"
    box

  private def tab(label: String, page: Node): Tab = new Tab:
    text = label
    content = page
