package gui

import scalafx.application.JFXApp3
import scalafx.scene.Scene
import scalafx.scene.control._
import scalafx.scene.layout._
import scalafx.geometry.{Insets, Pos}
import scalafx.collections.ObservableBuffer
import scalafx.scene.text.{Font, FontWeight}
import scalafx.event.ActionEvent
import scalafx.util.StringConverter
import scalafx.Includes._
import models._
import database.FoodDatabase

object NutriTrackApp extends JFXApp3 {

  private val foodDatabase = new FoodDatabase()
  private val currentMeal = new Meal("Custom Meal")
  private var mealItems = List[MealItem]()

  // UI components that need to be updated when food database changes
  // Chatgpt was used to manage multiple UI components
  private var foodListViews = List[ListView[Food]]()
  private var foodComboBoxes = List[ComboBox[Food]]()
  private var searchResultListViews = List[ListView[Food]]()

  // Initialize database on object creation
  foodDatabase.initializeWithSampleData()

  // Method to update all UI components when database changes
  //Chatgpt design this refresh mechanism
  private def refreshAllFoodLists(): Unit = {
    val allFoods = foodDatabase.getAll

    // Update all food ListViews
    //Chatgpt assisted with the component update logic
    foodListViews.foreach { listView =>
      listView.items = ObservableBuffer(allFoods: _*)
    }

    // Update all food ComboBoxes
    foodComboBoxes.foreach { comboBox =>
      val currentSelection = comboBox.value.value
      comboBox.items = ObservableBuffer(allFoods: _*)
      // Try to maintain selection if it still exists
      if (currentSelection != null && allFoods.contains(currentSelection)) {
        comboBox.value = currentSelection
      } else if (allFoods.nonEmpty) {
        comboBox.value = allFoods.head
      }
    }

    // Update search results (default to all foods)
    searchResultListViews.foreach { listView =>
      listView.items = ObservableBuffer(allFoods: _*)
    }
  }

  override def start(): Unit = {
    stage = new JFXApp3.PrimaryStage {
      title = "NutriTrack Pro - Nutritional Information Database"
      minWidth = 1000
      minHeight = 700
      width = 1200
      height = 800

      scene = new Scene {
        root = createMainLayout()
      }
    }
  }

  private def createMainLayout(): BorderPane = {
    val mainLayout = new BorderPane()

    // Header - fixed height, responsive width
    val header = new VBox {
      padding = Insets(20)
      alignment = Pos.Center
      style = "-fx-background-color: #2E8B57;"
      prefHeight = 100
      children = List(
        new Label("NutriTrack Pro") {
          font = Font.font("Arial", FontWeight.Bold, 28)
          style = "-fx-text-fill: #FFFFFF;"
        },
        new Label("Nutritional Information Database") {
          font = Font.font("Arial", 14)
          style = "-fx-text-fill: #FFFFFF;"
        }
      )
    }

    // Main content with tabs for 4 features
    val tabPane = new TabPane {
      // Make tabs fill available space
      tabClosingPolicy = TabPane.TabClosingPolicy.Unavailable
      // Chatgpt assist with creating tab organization and content structure
      tabs = List(
        createFoodManagementTab(),
        createSearchTab(),
        createMealPlanningTab(),
        createReportsTab()
      )
    }

    mainLayout.top = header
    mainLayout.center = tabPane

    // Set layout constraints
    BorderPane.setMargin(tabPane, Insets(10))

    mainLayout
  }

  // Feature 1: Food Management - Improved responsive layout
  private def createFoodManagementTab(): Tab = {
    new Tab {
      text = "1. Food Management"

      // Create responsive layout using VBox with proper constraints
      val mainContainer = new VBox {
        padding = Insets(15)
        spacing = 15
        fillWidth = true
      }

      // Title
      val titleLabel = new Label("Manage Food Database") {
        font = Font.font("Arial", FontWeight.Bold, 18)
        style = "-fx-text-fill: #2E8B57;"
      }

      // Form section with better grid layout
      val formSection = createFoodForm()

      // Separator
      val separator = new Separator()

      // Food list section
      val foodListSection = createFoodListSection()

      mainContainer.children = List(
        titleLabel,
        formSection,
        separator,
        foodListSection
      )

      // Make the food list section grow to fill remaining space
      // Chatgpt helped optimize layout growth priorities
      VBox.setVgrow(foodListSection, Priority.Always)

      content = new ScrollPane {
        content = mainContainer
        fitToWidth = true
        fitToHeight = true
        hbarPolicy = ScrollPane.ScrollBarPolicy.AsNeeded
        vbarPolicy = ScrollPane.ScrollBarPolicy.AsNeeded
      }
    }
  }

  private def createFoodForm(): VBox = {
    val nameField = new TextField {
      promptText = "Food Name"
      prefWidth = 200
    }
    val categoryCombo = new ComboBox[String] {
      items = ObservableBuffer("Vegetable", "Fruit", "Grain", "Protein")
      value = "Vegetable"
      prefWidth = 150
    }
    val caloriesField = new TextField {
      promptText = "Calories per 100g"
      prefWidth = 120
    }
    val proteinField = new TextField {
      promptText = "Protein (g)"
      prefWidth = 120
    }
    val carbsField = new TextField {
      promptText = "Carbs (g)"
      prefWidth = 120
    }
    val fatField = new TextField {
      promptText = "Fat (g)"
      prefWidth = 120
    }
    val fiberField = new TextField {
      promptText = "Fiber (g)"
      prefWidth = 120
    }
    val sugarField = new TextField {
      promptText = "Sugar (g)"
      prefWidth = 120
    }
    val sodiumField = new TextField {
      promptText = "Sodium (mg)"
      prefWidth = 120
    }

    val addButton = new Button("Add Food") {
      prefWidth = 100
      style = "-fx-background-color: #4CAF50; -fx-text-fill: white;"
      onAction = (_: ActionEvent) => {
        // Get the current food list view from the registered views
        val currentFoodListView = foodListViews.lastOption.getOrElse(null)
        if (currentFoodListView != null) {
          addFood(nameField, categoryCombo, caloriesField, proteinField, carbsField, fatField, fiberField, sugarField, sodiumField, currentFoodListView)
        }
      }
    }

    val deleteButton = new Button("Delete Selected") {
      prefWidth = 120
      style = "-fx-background-color: #f44336; -fx-text-fill: white;"
      onAction = (_: ActionEvent) => {
        val currentFoodListView = foodListViews.lastOption.getOrElse(null)
        if (currentFoodListView != null) {
          deleteFood(currentFoodListView)
        }
      }
    }

    // Used Chatgpt to assist with GridPane layout and column constraints
    val formGrid = new GridPane {
      padding = Insets(10)
      hgap = 10
      vgap = 10

      // Used Chatgpt to help optimize column constrains for responsive behavior
      columnConstraints = List(
        new ColumnConstraints { minWidth = 80; prefWidth = 100 },
        new ColumnConstraints { minWidth = 150; prefWidth = 200; hgrow = Priority.Sometimes },
        new ColumnConstraints { minWidth = 80; prefWidth = 100 },
        new ColumnConstraints { minWidth = 120; prefWidth = 150; hgrow = Priority.Sometimes }
      )

      add(new Label("Name:"), 0, 0)
      add(nameField, 1, 0)
      add(new Label("Category:"), 2, 0)
      add(categoryCombo, 3, 0)

      add(new Label("Calories:"), 0, 1)
      add(caloriesField, 1, 1)
      add(new Label("Protein:"), 2, 1)
      add(proteinField, 3, 1)

      add(new Label("Carbs:"), 0, 2)
      add(carbsField, 1, 2)
      add(new Label("Fat:"), 2, 2)
      add(fatField, 3, 2)

      add(new Label("Fiber:"), 0, 3)
      add(fiberField, 1, 3)
      add(new Label("Sugar:"), 2, 3)
      add(sugarField, 3, 3)

      add(new Label("Sodium:"), 0, 4)
      add(sodiumField, 1, 4)
    }

    val buttonBox = new HBox {
      spacing = 10
      alignment = Pos.CenterLeft
      children = List(addButton, deleteButton)
    }

    new VBox {
      spacing = 10
      children = List(
        new Label("Food Information") {
          font = Font.font("Arial", FontWeight.Bold, 14)
        },
        formGrid,
        buttonBox
      )
    }
  }

  private def createFoodListSection(): VBox = {
    val foodListView = new ListView[Food] {
      // Make list view responsive
      prefHeight = Region.USE_COMPUTED_SIZE
      minHeight = 200
    }

    // Initialize with current database contents
    refreshFoodListView(foodListView)

    // Register this ListView for updates
    foodListViews = foodListViews :+ foodListView

    val listContainer = new VBox {
      spacing = 10
      children = List(
        new Label("Food Database") {
          font = Font.font("Arial", FontWeight.Bold, 14)
        },
        foodListView
      )
    }

    // Make the ListView grow to fill available space
    VBox.setVgrow(foodListView, Priority.Always)

    listContainer
  }

  private def refreshFoodListView(listView: ListView[Food]): Unit = {
    listView.items = ObservableBuffer(foodDatabase.getAll: _*)
  }

  // Feature 2: Search & Filter - Improved layout
  private def createSearchTab(): Tab = {
    new Tab {
      text = "2. Search & Filter"

      val mainContainer = new VBox {
        padding = Insets(15)
        spacing = 15
        fillWidth = true
      }

      // Title
      val titleLabel = new Label("Search & Filter Foods") {
        font = Font.font("Arial", FontWeight.Bold, 18)
        style = "-fx-text-fill: #2E8B57;"
      }

      // Search controls
      val searchControls = createSearchControls()

      // Results section
      val resultsSection = createSearchResultsSection()

      mainContainer.children = List(
        titleLabel,
        searchControls,
        new Separator(),
        resultsSection
      )

      // Make results section grow
      VBox.setVgrow(resultsSection, Priority.Always)

      content = new ScrollPane {
        content = mainContainer
        fitToWidth = true
        fitToHeight = true
        hbarPolicy = ScrollPane.ScrollBarPolicy.AsNeeded
        vbarPolicy = ScrollPane.ScrollBarPolicy.AsNeeded
      }
    }
  }

  private def createSearchControls(): VBox = {
    val searchField = new TextField {
      promptText = "Search foods..."
      prefWidth = 200
    }
    val categoryFilter = new ComboBox[String] {
      items = ObservableBuffer("All", "Vegetable", "Fruit", "Grain", "Protein")
      value = "All"
      prefWidth = 120
    }
    val minCalField = new TextField {
      promptText = "Min Calories"
      prefWidth = 100
    }
    val maxCalField = new TextField {
      promptText = "Max Calories"
      prefWidth = 100
    }

    val searchButton = new Button("Search") {
      prefWidth = 80
      style = "-fx-background-color: #2196F3; -fx-text-fill: white;"
      onAction = (_: ActionEvent) => {
        val currentResultsView = searchResultListViews.lastOption.getOrElse(null)
        if (currentResultsView != null) {
          performSearch(searchField, categoryFilter, minCalField, maxCalField, currentResultsView)
        }
      }
    }

    val clearButton = new Button("Clear") {
      prefWidth = 80
      style = "-fx-background-color: #FF9800; -fx-text-fill: white;"
      onAction = (_: ActionEvent) => {
        searchField.text = ""
        categoryFilter.value = "All"
        minCalField.text = ""
        maxCalField.text = ""
        val currentResultsView = searchResultListViews.lastOption.getOrElse(null)
        if (currentResultsView != null) {
          currentResultsView.items = ObservableBuffer(foodDatabase.getAll: _*)
        }
      }
    }

    // Responsive search controls layout
    val topRow = new HBox {
      spacing = 10
      alignment = Pos.CenterLeft
      children = List(
        new Label("Search:"), searchField,
        new Label("Category:"), categoryFilter
      )
    }

    val bottomRow = new HBox {
      spacing = 10
      alignment = Pos.CenterLeft
      children = List(
        new Label("Calories:"), minCalField,
        new Label("to"), maxCalField,
        searchButton, clearButton
      )
    }

    new VBox {
      spacing = 10
      children = List(
        new Label("Search Criteria") {
          font = Font.font("Arial", FontWeight.Bold, 14)
        },
        topRow,
        bottomRow
      )
    }
  }

  private def createSearchResultsSection(): VBox = {
    val resultListView = new ListView[Food] {
      prefHeight = Region.USE_COMPUTED_SIZE
      minHeight = 300
    }

    // Initialize with all foods
    resultListView.items = ObservableBuffer(foodDatabase.getAll: _*)

    // Register this ListView for updates
    searchResultListViews = searchResultListViews :+ resultListView

    val resultsContainer = new VBox {
      spacing = 10
      children = List(
        new Label("Search Results") {
          font = Font.font("Arial", FontWeight.Bold, 14)
        },
        resultListView
      )
    }

    // Make the ListView grow to fill available space
    VBox.setVgrow(resultListView, Priority.Always)

    resultsContainer
  }

  // Feature 3: Nutritional Analysis & Meal Planning - Improved layout
  private def createMealPlanningTab(): Tab = {
    new Tab {
      text = "3. Meal Planning"

      val mainContainer = new VBox {
        padding = Insets(15)
        spacing = 15
        fillWidth = true
      }

      // Title
      val titleLabel = new Label("Meal Planning & Nutritional Analysis") {
        font = Font.font("Arial", FontWeight.Bold, 18)
        style = "-fx-text-fill: #2E8B57;"
      }

      // Meal controls
      val mealControls = createMealControls()

      // Main content area with meal list and nutrition analysis
      val contentArea = createMealContentArea()

      mainContainer.children = List(
        titleLabel,
        mealControls,
        new Separator(),
        contentArea
      )

      // Make content area grow
      VBox.setVgrow(contentArea, Priority.Always)

      content = new ScrollPane {
        content = mainContainer
        fitToWidth = true
        fitToHeight = true
        hbarPolicy = ScrollPane.ScrollBarPolicy.AsNeeded
        vbarPolicy = ScrollPane.ScrollBarPolicy.AsNeeded
      }
    }
  }

  private def createMealControls(): VBox = {
    val foodCombo = new ComboBox[Food] {
      items = ObservableBuffer(foodDatabase.getAll: _*)
      converter = StringConverter.toStringConverter[Food](food =>
        if (food != null) food.name else "")
      value = if (foodDatabase.getAll.nonEmpty) foodDatabase.getAll.head else null
      prefWidth = 200
    }

    // Register this ComboBox for updates
    foodComboBoxes = foodComboBoxes :+ foodCombo

    val portionField = new TextField {
      promptText = "Portion (grams)"
      text = "100"
      prefWidth = 120
    }

    val addToMealButton = new Button("Add to Meal") {
      prefWidth = 120
      style = "-fx-background-color: #4CAF50; -fx-text-fill: white;"
      onAction = (_: ActionEvent) => {
        // Find current meal components
        val currentMealListView = findCurrentMealListView()
        val currentNutritionArea = findCurrentNutritionArea()
        if (currentMealListView != null && currentNutritionArea != null) {
          addToMeal(foodCombo, portionField, currentMealListView, currentNutritionArea)
        }
      }
    }

    val clearMealButton = new Button("Clear Meal") {
      prefWidth = 100
      style = "-fx-background-color: #f44336; -fx-text-fill: white;"
      onAction = (_: ActionEvent) => {
        val currentMealListView = findCurrentMealListView()
        val currentNutritionArea = findCurrentNutritionArea()
        if (currentMealListView != null && currentNutritionArea != null) {
          clearMeal(currentMealListView, currentNutritionArea)
        }
      }
    }

    val controlsRow = new HBox {
      spacing = 10
      alignment = Pos.CenterLeft
      children = List(
        new Label("Food:"), foodCombo,
        new Label("Portion:"), portionField,
        addToMealButton, clearMealButton
      )
    }

    new VBox {
      spacing = 10
      children = List(
        new Label("Add Foods to Meal") {
          font = Font.font("Arial", FontWeight.Bold, 14)
        },
        controlsRow
      )
    }
  }

  private def createMealContentArea(): HBox = {
    val mealListView = new ListView[String] {
      prefHeight = Region.USE_COMPUTED_SIZE
      minHeight = 200
    }

    val nutritionArea = new TextArea {
      editable = false
      prefRowCount = 15
      wrapText = true
      text = "Add foods to see nutritional analysis..."
    }

    val leftPanel = new VBox {
      spacing = 10
      prefWidth = 300
      minWidth = 250
      children = List(
        new Label("Current Meal") {
          font = Font.font("Arial", FontWeight.Bold, 14)
        },
        mealListView
      )
    }

    val rightPanel = new VBox {
      spacing = 10
      children = List(
        new Label("Nutritional Analysis") {
          font = Font.font("Arial", FontWeight.Bold, 14)
        },
        nutritionArea
      )
    }

    // Set growth priorities
    VBox.setVgrow(mealListView, Priority.Always)
    VBox.setVgrow(nutritionArea, Priority.Always)
    HBox.setHgrow(rightPanel, Priority.Always)

    // Store references for event handling
    mealListViewRef = Some(mealListView)
    nutritionAreaRef = Some(nutritionArea)

    new HBox {
      spacing = 15
      children = List(leftPanel, rightPanel)
    }
  }

  // References for meal planning components
  private var mealListViewRef: Option[ListView[String]] = None
  private var nutritionAreaRef: Option[TextArea] = None

  private def findCurrentMealListView(): ListView[String] = mealListViewRef.orNull
  private def findCurrentNutritionArea(): TextArea = nutritionAreaRef.orNull

  // Feature 4: Health Reports & Recommendations - Improved layout
  private def createReportsTab(): Tab = {
    new Tab {
      text = "4. Health Reports"

      val mainContainer = new VBox {
        padding = Insets(15)
        spacing = 15
        fillWidth = true
      }

      // Title
      val titleLabel = new Label("Health Reports & Recommendations") {
        font = Font.font("Arial", FontWeight.Bold, 18)
        style = "-fx-text-fill: #2E8B57;"
      }

      // Report display area
      val reportArea = new TextArea {
        editable = false
        wrapText = true
        prefRowCount = 25
        style = "-fx-font-family: 'Courier New'; -fx-font-size: 12px;"
        text = "Click a button above to generate reports..."
      }

      // Control buttons (pass reportArea reference)
      val controlsSection = createReportControls(reportArea)

      mainContainer.children = List(
        titleLabel,
        controlsSection,
        new Separator(),
        new Label("Report Output") {
          font = Font.font("Arial", FontWeight.Bold, 14)
        },
        reportArea
      )

      // Make report area grow
      VBox.setVgrow(reportArea, Priority.Always)

      content = new ScrollPane {
        content = mainContainer
        fitToWidth = true
        fitToHeight = true
        hbarPolicy = ScrollPane.ScrollBarPolicy.AsNeeded
        vbarPolicy = ScrollPane.ScrollBarPolicy.AsNeeded
      }
    }
  }

  private def createReportControls(reportArea: TextArea): VBox = {
    val generateButton = new Button("Generate Health Report") {
      prefWidth = 200
      style = "-fx-background-color: #9C27B0; -fx-text-fill: white;"
      onAction = (_: ActionEvent) => {
        generateHealthReport(reportArea)
      }
    }

    val topFoodsButton = new Button("Show Top 10 Healthiest Foods") {
      prefWidth = 220
      style = "-fx-background-color: #FF5722; -fx-text-fill: white;"
      onAction = (_: ActionEvent) => {
        showTopHealthiestFoods(reportArea)
      }
    }

    val buttonsRow = new HBox {
      spacing = 15
      alignment = Pos.CenterLeft
      children = List(generateButton, topFoodsButton)
    }

    new VBox {
      spacing = 10
      children = List(
        new Label("Available Reports") {
          font = Font.font("Arial", FontWeight.Bold, 14)
        },
        buttonsRow
      )
    }
  }

  // Reference for reports components
  private var reportAreaRef: Option[TextArea] = None

  private def findCurrentReportArea(): TextArea = reportAreaRef.orNull

  // Keep existing event handler methods unchanged
  private def addFood(nameField: TextField, categoryCombo: ComboBox[String],
                      caloriesField: TextField, proteinField: TextField,
                      carbsField: TextField, fatField: TextField,
                      fiberField: TextField, sugarField: TextField, sodiumField: TextField,
                      listView: ListView[Food]): Unit = {
    try {
      val name = nameField.text.value.trim
      val category = categoryCombo.value.value
      val caloriesText = caloriesField.text.value.trim
      val proteinText = proteinField.text.value.trim
      val carbsText = carbsField.text.value.trim
      val fatText = fatField.text.value.trim
      val fiberText = fiberField.text.value.trim
      val sugarText = sugarField.text.value.trim
      val sodiumText = sodiumField.text.value.trim

      // Chatgpt was used to assist with error handling patterns
      if (name.nonEmpty && caloriesText.nonEmpty) {
        val calories = caloriesText.toDouble
        val protein = if (proteinText.nonEmpty) proteinText.toDouble else 0.0
        val carbs = if (carbsText.nonEmpty) carbsText.toDouble else 0.0
        val fat = if (fatText.nonEmpty) fatText.toDouble else 0.0
        val fiber = if (fiberText.nonEmpty) fiberText.toDouble else 0.0
        val sugar = if (sugarText.nonEmpty) sugarText.toDouble else 0.0
        val sodium = if (sodiumText.nonEmpty) sodiumText.toDouble else 0.0

        if (calories >= 0) {
          val nutrition = NutritionData(calories, protein, carbs, fat, fiber, sugar, sodium)
          val food = Food(category, name, nutrition)
          foodDatabase.add(food)

          // Update ALL UI components across all tabs
          refreshAllFoodLists()

          // Clear form
          nameField.text = ""
          caloriesField.text = ""
          proteinField.text = ""
          carbsField.text = ""
          fatField.text = ""
          fiberField.text = ""
          sugarField.text = ""
          sodiumField.text = ""

          showAlert("Success", s"Added $name to database!\nNow available in all tabs.\nHealth Score: ${f"${food.getHealthScore}%.2f"}")
        } else {
          showAlert("Error", "Calories must be non-negative!")
        }
      } else {
        showAlert("Error", "Please enter food name and calories!")
      }
    } catch {
      case _: NumberFormatException => showAlert("Error", "Please enter valid numbers for nutritional values!")
    }
  }

  private def deleteFood(listView: ListView[Food]): Unit = {
    val selected = listView.selectionModel.value.getSelectedItem
    if (selected != null) {
      foodDatabase.remove(selected)

      // Update ALL UI components across all tabs
      refreshAllFoodLists()

      showAlert("Success", s"Deleted ${selected.name} from database!\nRemoved from all tabs.")
    } else {
      showAlert("Error", "Please select a food to delete!")
    }
  }

  // Event handlers for Search
  private def performSearch(searchField: TextField, categoryFilter: ComboBox[String],
                            minCalField: TextField, maxCalField: TextField,
                            resultListView: ListView[Food]): Unit = {
    var results = foodDatabase.getAll

    // Apply text search
    val searchText = searchField.text.value.trim
    if (searchText.nonEmpty) {
      results = foodDatabase.search(results, searchText)
    }

    // Apply category filter
    val category = categoryFilter.value.value
    if (category != "All") {
      results = results.filter(_.category == category)
    }

    // Apply calorie range filter
    try {
      val minCalText = minCalField.text.value.trim
      val maxCalText = maxCalField.text.value.trim

      val minCal = if (minCalText.nonEmpty) minCalText.toDouble else 0.0
      val maxCal = if (maxCalText.nonEmpty) maxCalText.toDouble else Double.MaxValue

      results = results.filter(food => {
        val cal = food.nutritionPer100g.calories
        cal >= minCal && cal <= maxCal
      })
    } catch {
      case _: NumberFormatException =>
        showAlert("Warning", "Invalid calorie range values ignored")
    }

    resultListView.items = ObservableBuffer(results: _*)
  }

  // Event handlers for Meal Planning
  private def addToMeal(foodCombo: ComboBox[Food], portionField: TextField,
                        mealListView: ListView[String], nutritionArea: TextArea): Unit = {
    val selectedFood = foodCombo.value.value
    if (selectedFood != null) {
      try {
        val portionText = portionField.text.value.trim
        if (portionText.nonEmpty) {
          val portion = portionText.toDouble
          if (portion > 0) {
            val mealItem = MealItem(selectedFood, portion)
            mealItems = mealItems :+ mealItem

            updateMealDisplay(mealListView, nutritionArea)
            showAlert("Success", s"Added ${selectedFood.name} (${portion}g) to meal!")
          } else {
            showAlert("Error", "Please enter a positive portion size!")
          }
        } else {
          showAlert("Error", "Please enter a portion size!")
        }
      } catch {
        case _: NumberFormatException => showAlert("Error", "Please enter a valid number for portion!")
      }
    } else {
      showAlert("Error", "Please select a food!")
    }
  }

  private def clearMeal(mealListView: ListView[String], nutritionArea: TextArea): Unit = {
    mealItems = List.empty
    updateMealDisplay(mealListView, nutritionArea)
  }

  private def updateMealDisplay(mealListView: ListView[String], nutritionArea: TextArea): Unit = {
    // Update meal list
    val mealStrings = mealItems.map(item => s"${item.food.name} - ${item.portionGrams}g")
    mealListView.items = ObservableBuffer(mealStrings: _*)

    // Update nutrition analysis
    if (mealItems.nonEmpty) {
      val meal = new Meal("Current Meal", mealItems)
      val nutrition = meal.getTotalNutrition
      val analysis =
        s"""
           |NUTRITIONAL ANALYSIS
           |====================
           |Total Calories: ${f"${nutrition.calories}%.1f"}
           |Protein: ${f"${nutrition.protein}%.1f"}g
           |Carbohydrates: ${f"${nutrition.carbs}%.1f"}g
           |Fat: ${f"${nutrition.fat}%.1f"}g
           |Fiber: ${f"${nutrition.fiber}%.1f"}g
           |Sugar: ${f"${nutrition.sugar}%.1f"}g
           |Sodium: ${f"${nutrition.sodium}%.1f"}mg
           |
           |Health Score: ${f"${meal.getHealthScore}%.2f"}
           |
           |MEAL COMPOSITION
           |================
           |${mealItems.zipWithIndex.map { case (item, idx) =>
          val itemNutrition = item.getNutrition
          s"${idx + 1}. ${item.food.name}: ${item.portionGrams}g (${f"${itemNutrition.calories}%.1f"} cal)"
        }.mkString("\n")}
           |
           |PORTION BREAKDOWN
           ||================
           ||Total Weight: ${f"${mealItems.map(_.portionGrams).sum}%.1f"}g
           ||Number of Items: ${mealItems.length}
      """.stripMargin

      nutritionArea.text = analysis
    } else {
      nutritionArea.text = "Add foods to see nutritional analysis..."
    }
  }

  // Event handlers for Reports
  private def generateHealthReport(reportArea: TextArea): Unit = {
    val allFoods = foodDatabase.getAll

    if (allFoods.isEmpty) {
      reportArea.text = "No foods in database. Please add some foods first."
      return
    }

    val categories = allFoods.groupBy(_.category)

    // Chatgpt assisted with report formatting and structure
    val report = s"""
NUTRITRACKPRO - COMPREHENSIVE HEALTH REPORT
============================================

DATABASE OVERVIEW
================
Total Foods in Database: ${allFoods.size}
Categories: ${categories.keys.mkString(", ")}

CATEGORY BREAKDOWN
=================
${categories.map { case (category, foods) =>
      val avgHealthScore = if (foods.nonEmpty) foods.map(_.getHealthScore).sum / foods.size else 0.0
      s"$category: ${foods.size} items (Avg Health Score: ${f"$avgHealthScore%.2f"})"
    }.mkString("\n")}

TOP NUTRITIONAL RECOMMENDATIONS
==============================
${foodDatabase.getTopHealthiest(5).zipWithIndex.map { case (food, idx) =>
      s"${idx + 1}. ${food.name} (${food.category}) - Health Score: ${f"${food.getHealthScore}%.2f"}"
    }.mkString("\n")}

CALORIE DISTRIBUTION
===================
Low Calorie (<50): ${allFoods.count(_.nutritionPer100g.calories < 50)} foods
Medium Calorie (50-200): ${allFoods.count(f => f.nutritionPer100g.calories >= 50 && f.nutritionPer100g.calories <= 200)} foods
High Calorie (>200): ${allFoods.count(_.nutritionPer100g.calories > 200)} foods

PROTEIN POWERHOUSES (>10g protein per 100g)
==========================================
${allFoods.filter(_.nutritionPer100g.protein > 10).map(f =>
      s"• ${f.name}: ${f"${f.nutritionPer100g.protein}%.1f"}g protein"
    ).mkString("\n")}

HEALTH RECOMMENDATIONS
=====================
1. Focus on foods with high health scores for optimal nutrition
2. Include variety from all food categories
3. Balance macronutrients (protein, carbs, fats) in your meals
4. Choose whole grains over refined options when possible
5. Organic vegetables provide additional nutritional benefits

Report generated on: ${java.time.LocalDateTime.now().toString}
    """.trim

    reportArea.text = report
  }

  private def showTopHealthiestFoods(reportArea: TextArea): Unit = {
    val topFoods = foodDatabase.getTopHealthiest(10)

    if (topFoods.isEmpty) {
      reportArea.text = "No foods in database. Please add some foods first."
      return
    }

    val report = s"""
TOP 10 HEALTHIEST FOODS IN DATABASE
===================================

${topFoods.zipWithIndex.map { case (food, idx) =>
      val nutrition = food.nutritionPer100g
      s"""${idx + 1}. ${food.name.toUpperCase} (${food.category})
   Health Score: ${f"${food.getHealthScore}%.2f"}
   Calories: ${f"${nutrition.calories}%.0f"} | Protein: ${f"${nutrition.protein}%.1f"}g
   Description: ${food.getDescription}
   Key Benefits: ${if (nutrition.protein > 5) "High Protein " else ""}${if (nutrition.fiber > 2) "High Fiber " else ""}${if (nutrition.calories < 50) "Low Calorie" else ""}
""".stripMargin
    }.mkString("\n")}

HEALTH SCORE EXPLANATION
========================
The health score is calculated based on:
• Protein content (positive factor)
• Fiber content (positive factor) 
• Sugar content (negative factor)
• Sodium content (negative factor)
• Additional bonuses for organic/whole foods

Higher scores indicate more nutritionally dense foods that support
UN Goal 2: Zero Hunger and improved nutrition.
    """.trim

    reportArea.text = report
  }

  private def showAlert(alertTitle: String, message: String): Unit = {
    val alert = new Alert(Alert.AlertType.Information) {
      initOwner(stage)
      title = alertTitle
      headerText = None
      contentText = message
    }
    alert.showAndWait()
  }
}