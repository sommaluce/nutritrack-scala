package gui

import database.FoodDatabase
import models.*
import java.io.IOException
import java.nio.file.Path
import java.sql.SQLException
import java.time.LocalDate
import javafx.stage.FileChooser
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
  private val mealChoice = mealPicker(Meal.Breakfast)
  private val edit = button("Edit entry", false)(editSelectedEntry())
  private val favorite = button("Add favorite", false)(toggleFavorite())
  private val removeEntry = button("Remove entry", false)(deleteEntry())
  private val removeFood = button("Remove food", false)(deleteFood())
  private val savedMeals = new ListView[SavedMeal]:
    id = "saved-meals"
    accessibleText = "Saved meals"
  private val savedStatus = caption("")
  private val fileStatus = caption("")
  private val reportSummary = caption("")
  private val logSaved = button("Log saved meal")(useSavedMeal())
  private val removeSaved = button("Remove saved meal", false)(deleteSavedMeal())

  val root: BorderPane =
    val tabPane = new TabPane:
      tabClosingPolicy = TabPane.TabClosingPolicy.Unavailable
      tabs = Seq(tab("Daily journal", journalPage()), tab("Food catalog", catalogPage()),
        tab("Saved meals", savedPage()), tab("7-day report", reportPage()))
    val tools = new MenuButton("Journal file"):
      items = Seq(menu("Export CSV")(exportCsv()), menu("Back up journal")(backUpJournal()),
        menu("Restore from backup…")(restoreJournal()))
    val title = new VBox(3, row(styled("NutriTrack", "brand"), spacer(), tools), fileStatus)
    fileStatus.visible <== fileStatus.text.isNotEqualTo("")
    fileStatus.managed <== fileStatus.visible
    title.styleClass += "masthead"
    new BorderPane:
      top = title
      center = tabPane
      styleClass += "shell"

  day.value.onChange((_, _, _) => guard(journalStatus)(refreshJournal()))
  journal.selectionModel().selectedIndex.onChange: (_, _, index) =>
    removeEntry.disable = index.intValue < 0
    edit.disable = index.intValue < 0
  savedMeals.selectionModel().selectedItem.onChange: (_, _, selection) =>
    logSaved.disable = selection == null
    removeSaved.disable = selection == null
  foods.selectionModel().selectedItem.onChange((_, _, food) =>
    removeFood.disable = food == null
    favorite.disable = food == null
    setFavoriteText(Option(food))
    foodDetails.text = Option(food).fold("Select a food to see nutrition per 100 g.")(f =>
      NutritionData.labels.zip(f.per100g.values).map((label, value) => s"$label  ${number(value)}").mkString("   ·   ")))
  query.text.onChange((_, _, _) => guard(catalogStatus)(refreshCatalog()))
  category.value.onChange((_, _, _) => guard(catalogStatus)(refreshCatalog()))
  removeEntry.disable = true
  edit.disable = true
  favorite.disable = true
  removeFood.disable = true
  logSaved.disable = true
  removeSaved.disable = true
  refreshFoods()
  refreshJournal()
  refreshSavedMeals()

  private def journalPage(): Node =
    val dateControls = row(
      button("‹", false)(day.value = selectedDay.minusDays(1)), day,
      button("›", false)(day.value = selectedDay.plusDays(1)),
      button("Today", false)(day.value = LocalDate.now()))
    val grams = field("e.g. 150")
    grams.prefColumnCount = 7
    foodChoice.prefWidth = 232
    val add = button("Log food"):
      guard(journalStatus):
        val food = Option(foodChoice.value.value).getOrElse(throw IllegalArgumentException("Select a food"))
        store.log(selectedDay, mealChoice.value.value, food.id, Input.amount(grams.text.value, "Portion"))
        grams.clear()
        refreshJournal()
        refreshPicker()
        journalStatus.text = s"Logged ${food.name}."
    val entryForm = new FlowPane(9, 9):
      children = Seq(labeled("Food", foodChoice), labeled("Meal", mealChoice), labeled("Portion (g)", grams), add)
      alignment = Pos.BottomLeft
      rowValignment = VPos.Bottom
    val actions = new MenuButton("Meal actions"):
      items = Seq(menu("Save this meal…")(saveCurrentMeal()), menu("Copy yesterday’s meal…")(copyYesterday()))
    val entries = new VBox(9, row(styled("Logged foods", "heading"), spacer(), edit, removeEntry, actions), journal):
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
    val browse = panel("Food catalog", filters, foods, foodDetails, row(favorite, removeFood))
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
      caption("Seven days ending on the journal date. Averages include logged days."), reportSummary, week):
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
    val report = JournalReport.endingOn(end, recent)
    reportSummary.text = report.dailyAverage match
      case Some(avg) =>
        s"${report.loggedDays} of 7 days logged  ·  Average ${number(avg.calories)} kcal and ${number(avg.protein)} g protein"
      case None => "No days logged this week."
    val max = report.days.map(_.nutrition.calories).max.max(BigDecimal(1))
    week.children = report.days.map: summary =>
      val energy = summary.nutrition.calories
      val bar = new ProgressBar:
        progress = (energy / max).toDouble
        maxWidth = Double.MaxValue
      HBox.setHgrow(bar, Priority.Always)
      val countLabel = if summary.count == 1 then "entry" else "entries"
      val display = if summary.count == 0 then "No entries" else
        s"${number(energy)} kcal  ·  ${summary.count} $countLabel"
      val amount = styled(display, "report-value")
      amount.minWidth = 158
      val dateLabel = styled(summary.day.toString, "report-date")
      dateLabel.minWidth = 103
      val item = row(dateLabel, bar, amount)
      item.styleClass += "report-row"
      item

  private def savedPage(): Node =
    val content = panel("Saved meals", savedMeals, row(logSaved, removeSaved), savedStatus)
    savedMeals.placeholder = caption("Save a meal from the daily journal to use it again.")
    VBox.setVgrow(savedMeals, Priority.Always)
    new VBox(content):
      styleClass += "page"
      VBox.setVgrow(content, Priority.Always)

  private def refreshSavedMeals(): Unit =
    savedMeals.items = ObservableBuffer.from(store.savedMeals)

  private def editSelectedEntry(): Unit =
    visibleEntries.lift(journal.selectionModel().selectedIndex.value).foreach: entry =>
      val date = new DatePicker(entry.day):
        editable = false
      val meal = mealPicker(entry.meal)
      val portion = field("Portion (g)")
      portion.text = entry.grams.bigDecimal.toPlainString
      editor(s"Edit ${entry.food}", "Save entry", new VBox(8,
        labeled("Date", date), labeled("Meal", meal), labeled("Portion (g)", portion))):
        store.editEntry(entry.id, date.value.value, meal.value.value, Input.amount(portion.text.value, "Portion"))
        refreshJournal()
        refreshPicker()
        journalStatus.text = s"Entry saved for ${date.value.value}."

  private def saveCurrentMeal(): Unit = guard(journalStatus):
    val meal = mealChoice.value.value
    val portions = visibleEntries.filter(_.meal == meal).map(_.portion)
    require(portions.nonEmpty, s"Log foods in ${meal.label} before saving it as a meal")
    val name = field("e.g. Weekday breakfast")
    editor("Save meal", "Save meal", new VBox(8, labeled("Meal name", name),
      caption(s"${meal.label} · ${portions.size} portions"))):
      store.saveMeal(name.text.value, portions)
      refreshSavedMeals()
      journalStatus.text = "Meal saved."

  private def copyYesterday(): Unit = guard(journalStatus):
    val today = selectedDay
    val yesterday = today.minusDays(1)
    val meal = mealChoice.value.value
    val portions = store.entries(yesterday, yesterday).filter(_.meal == meal).map(_.portion)
    require(portions.nonEmpty, s"No ${meal.label.toLowerCase} entries on $yesterday")
    editPortions(s"Copy meal from $yesterday", today, meal, portions)

  private def useSavedMeal(): Unit = guard(savedStatus):
    Option(savedMeals.selectionModel().selectedItem.value).foreach: saved =>
      editPortions(s"Log ${saved.name}", selectedDay, mealChoice.value.value, store.savedPortions(saved))

  private def editPortions(title: String, defaultDay: LocalDate, defaultMeal: Meal, portions: Vector[Portion]): Unit =
    require(portions.nonEmpty, "This meal has no portions")
    val date = new DatePicker(defaultDay):
      editable = false
    val meal = mealPicker(defaultMeal)
    val fields = portions.map: portion =>
      val input = field("grams")
      input.prefColumnCount = 8
      input.text = portion.grams.bigDecimal.toPlainString
      input
    val rows = new VBox(6, portions.zip(fields).map((portion, input) => labeled(s"${portion.food} (g)", input))*)
    val scroller = new ScrollPane:
      content = rows
      fitToWidth = true
      prefViewportHeight = math.min(280, portions.size * 68)
    editor(title, "Log portions", new VBox(9, row(labeled("Date", date), labeled("Meal", meal)), scroller)):
      val edited = portions.zip(fields).map((portion, input) =>
        portion.copy(grams = Input.amount(input.text.value, portion.food)))
      store.logMeal(date.value.value, meal.value.value, edited)
      day.value = date.value.value
      refreshJournal()
      refreshPicker()
      journalStatus.text = s"Logged ${edited.size} portions."
      savedStatus.text = s"Meal logged for ${date.value.value}."

  private def deleteSavedMeal(): Unit = guard(savedStatus):
    Option(savedMeals.selectionModel().selectedItem.value).foreach: saved =>
      store.removeSavedMeal(saved)
      refreshSavedMeals()
      savedStatus.text = "Saved meal removed."

  private def toggleFavorite(): Unit = guard(catalogStatus):
    val selected = Option(foods.selectionModel().selectedItem.value)
    selected.foreach: food =>
      val enable = !store.favoriteIds.contains(food.id)
      store.setFavorite(food.id, enable)
      setFavoriteText(selected)
      refreshPicker()
      catalogStatus.text = if enable then "Added to favorites." else "Removed from favorites."

  private def setFavoriteText(food: Option[Food]): Unit =
    favorite.text = if food.exists(item => store.favoriteIds.contains(item.id)) then
      "Remove favorite"
    else "Add favorite"

  private def mealPicker(initial: Meal): ComboBox[Meal] = new ComboBox[Meal]:
    items = ObservableBuffer.from(Meal.values)
    selectionModel().select(initial)

  private def menu(text: String)(action: => Unit): MenuItem = new MenuItem(text):
    onAction = _ => action

  private def editor(title: String, submit: String, content: Node)(action: => Unit): Unit =
    val dialog = new javafx.scene.control.Dialog[javafx.scene.control.ButtonType]()
    dialog.setTitle(title)
    dialog.initOwner(root.delegate.getScene.getWindow)
    val pane = dialog.getDialogPane
    pane.getStylesheets.addAll(root.delegate.getScene.getStylesheets)
    val notice = caption("")
    pane.setContent(new VBox(8, content, notice).delegate)
    val ok = new javafx.scene.control.ButtonType(submit, javafx.scene.control.ButtonBar.ButtonData.OK_DONE)
    pane.getButtonTypes.addAll(ok, javafx.scene.control.ButtonType.CANCEL)
    pane.lookupButton(ok).addEventFilter(javafx.event.ActionEvent.ACTION,
      (event: javafx.event.ActionEvent) => if !attempt(notice)(action) then event.consume())
    dialog.showAndWait()

  private def exportCsv(): Unit = guard(fileStatus):
    chooseFile("Export journal as CSV", "nutritrack.csv", "*.csv", save = true).foreach: target =>
      store.exportCsv(target)
      fileStatus.text = s"Exported ${target.getFileName}."

  private def backUpJournal(): Unit = guard(fileStatus):
    chooseFile("Back up journal", s"nutritrack-${LocalDate.now()}.sqlite", "*.sqlite", save = true).foreach: target =>
      store.backup(target)
      fileStatus.text = s"Saved backup ${target.getFileName}."

  private def restoreJournal(): Unit = guard(fileStatus):
    chooseFile("Open a NutriTrack backup", "", "*.sqlite", save = false).foreach: source =>
      editor("Restore journal", "Restore", caption(
        "The backup will replace the current journal. NutriTrack saves a recovery copy first.")):
        val recovery = store.restore(source)
        refreshFoods()
        refreshSavedMeals()
        refreshJournal()
        fileStatus.text = s"Restored journal. Recovery copy: ${recovery.getFileName}"

  private def chooseFile(title: String, filename: String, pattern: String, save: Boolean): Option[Path] =
    val chooser = new FileChooser()
    val owner = root.delegate.getScene.getWindow
    chooser.setTitle(title)
    if save then chooser.setInitialFileName(filename)
    chooser.getExtensionFilters.add(new FileChooser.ExtensionFilter(pattern, pattern))
    Option(if save then chooser.showSaveDialog(owner) else chooser.showOpenDialog(owner)).map(_.toPath)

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
    refreshPicker()
    refreshCatalog()

  private def refreshPicker(): Unit =
    val selected = Option(foodChoice.value.value).map(_.id)
    val favorites = store.favoriteIds
    val preferred = (store.recentFoodNames ++ store.frequentFoodNames).distinct.zipWithIndex.toMap
    val sorted = store.foods().sortBy: food =>
      (if favorites.contains(food.id) then 0 else 1,
        preferred.getOrElse(food.name.toLowerCase(java.util.Locale.ROOT), Int.MaxValue),
        food.name.toLowerCase(java.util.Locale.ROOT))
    foodChoice.items = ObservableBuffer.from(sorted)
    foodChoice.value = sorted.find(food => selected.contains(food.id)).orElse(sorted.headOption).orNull

  private def deleteEntry(): Unit = guard(journalStatus):
    visibleEntries.lift(journal.selectionModel().selectedIndex.value).foreach: entry =>
      store.removeEntry(entry.id)
      refreshJournal()
      refreshPicker()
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
    attempt(status)(action)
    ()

  private def attempt(status: Label)(action: => Unit): Boolean =
    try
      action
      true
    catch
      case error: IllegalArgumentException =>
        status.text = error.getMessage.stripPrefix("requirement failed: ")
        false
      case _: java.nio.file.FileAlreadyExistsException =>
        status.text = "That file already exists. Choose a new filename."
        false
      case _: IOException =>
        status.text = "The file could not be read or written."
        false
      case _: SQLException =>
        status.text = "The journal operation failed. Check the file or try again."
        false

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
