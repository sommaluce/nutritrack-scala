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
  private var foodListViews = List[ListView[Food]]()
  private var foodComboBoxes = List[ComboBox[Food]]()
  private var searchResultListViews = List[ListView[Food]]()

  // Initialize database on object creation
  foodDatabase.initializeWithSampleData()

  // Method to update all UI components when database changes
  private def refreshAllFoodLists(): Unit = {
    val allFoods = foodDatabase.getAll

    // Update all food ListViews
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
      width = 1200
      height = 800

      scene = new Scene {
        root = createMainLayout()
      }
    }
  }

  private def createMainLayout(): BorderPane = {
    val mainLayout = new BorderPane()

    // Header
    val header = new VBox {
      padding = Insets(20)
      alignment = Pos.Center
      style = "-fx-background-color:#2E8B57;"
      children = List(
        new Label("NutriTrack Pro") {
          font = Font.font("Arial", FontWeight.Bold, 28)
          style = "-fx-text-fill:#FFFFFF;"
        },
        new Label("Nutritional Information Database") {
          font = Font.font("Arial", 14)
          style = "-fx-text-fill:#FFFFFF;"
        }
      )
    }

    // Main content with tabs for 4 features
    val tabPane = new TabPane {
      tabs = List(
        createFoodManagementTab(),
        createSearchTab(),
        createMealPlanningTab(),
        createReportsTab()
      )
    }

    mainLayout.top = header
    mainLayout.center = tabPane
    mainLayout
  }

  // Feature 1: Food Management
  private def createFoodManagementTab(): Tab = {
    new Tab {
      text = "1. Food Management"
      closable = false

      val foodListView: ListView[Food] = new ListView[Food] {
        items = ObservableBuffer(foodDatabase.getAll: _*)
        prefHeight = 300
      }

      // Register this ListView for updates
      foodListViews = foodListViews :+ foodListView

      val nameField: TextField = new TextField { promptText = "Food Name" }
      val categoryCombo: ComboBox[String] = new ComboBox[String] {
        items = ObservableBuffer("Vegetable", "Fruit", "Grain", "Protein")
        value = "Vegetable"
      }
      val caloriesField: TextField = new TextField { promptText = "Calories per 100g" }
      val proteinField: TextField = new TextField { promptText = "Protein (g)" }
      val carbsField: TextField = new TextField { promptText = "Carbs (g)" }
      val fatField: TextField = new TextField { promptText = "Fat (g)" }

      val addButton: Button = new Button("Add Food") {
        onAction = (_: ActionEvent) => addFood(nameField, categoryCombo, caloriesField, proteinField, carbsField, fatField, foodListView)
      }

      val deleteButton: Button = new Button("Delete Selected") {
        onAction = (_: ActionEvent) => deleteFood(foodListView)
      }

      val formGrid: GridPane = new GridPane {
        padding = Insets(10)
        hgap = 10
        vgap = 10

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
        add(addButton, 1, 3)
        add(deleteButton, 2, 3)
      }

      content = new VBox {
        padding = Insets(10)
        spacing = 10
        children = List(
          new Label("Manage Food Database") { font = Font.font("Arial",FontWeight.Bold,16) },
          formGrid,
          new Separator(),
          new Label("Food Database") { font = Font.font("Arial",FontWeight.Bold,14) },
          foodListView
        )
      }
    }
  }

  // Feature 2: Search & Filter
  private def createSearchTab(): Tab = {
    new Tab {
      text = "2. Search & Filter"
      closable = false

      val searchField: TextField = new TextField { promptText = "Search foods..." }
      val categoryFilter: ComboBox[String] = new ComboBox[String] {
        items = ObservableBuffer("All", "Vegetable", "Fruit", "Grain", "Protein")
        value = "All"
      }
      val minCalField: TextField = new TextField { promptText = "Min Calories" }
      val maxCalField: TextField = new TextField { promptText = "Max Calories" }

      val resultListView: ListView[Food] = new ListView[Food] {
        items = ObservableBuffer(foodDatabase.getAll: _*)
        prefHeight = 400
      }

      // Register this ListView for updates
      searchResultListViews = searchResultListViews :+ resultListView

      val searchButton: Button = new Button("Search") {
        onAction = (_: ActionEvent) => performSearch(searchField, categoryFilter, minCalField, maxCalField, resultListView)
      }

      val clearButton: Button = new Button("Clear") {
        onAction = (_: ActionEvent) => {
          searchField.text = ""
          categoryFilter.value = "All"
          minCalField.text = ""
          maxCalField.text = ""
          resultListView.items = ObservableBuffer(foodDatabase.getAll: _*)
        }
      }

      val searchControls: HBox = new HBox {
        spacing = 10
        padding = Insets(10)
        children = List(
          new Label("Search:"), searchField,
          new Label("Category:"), categoryFilter,
          new Label("Calories:"), minCalField, new Label("to"), maxCalField,
          searchButton, clearButton
        )
      }

      content = new VBox {
        padding = Insets(10)
        spacing = 10
        children = List(
          new Label("Search & Filter Foods") { font = Font.font("Arial",FontWeight.Bold,16) },
          searchControls,
          new Label("Search Results") { font = Font.font("Arial",FontWeight.Bold,14) },
          resultListView
        )
      }
    }
  }

  // Feature 3: Nutritional Analysis & Meal Planning
  private def createMealPlanningTab(): Tab = {
    new Tab {
      text = "3. Meal Planning"
      closable = false

      val foodCombo: ComboBox[Food] = new ComboBox[Food] {
        items = ObservableBuffer(foodDatabase.getAll: _*)
        converter = StringConverter.toStringConverter[Food](food =>
          if (food != null) food.name else "")
        value = if (foodDatabase.getAll.nonEmpty) foodDatabase.getAll.head else null
      }

      // Register this ComboBox for updates
      foodComboBoxes = foodComboBoxes :+ foodCombo

      val portionField: TextField = new TextField {
        promptText = "Portion (grams)"
        text = "100"
      }

      val mealListView: ListView[String] = new ListView[String] {
        prefHeight = 200
      }

      val nutritionArea: TextArea = new TextArea {
        editable = false
        prefRowCount = 8
        text = "Add foods to see nutritional analysis..."
      }

      val addToMealButton: Button = new Button("Add to Meal") {
        onAction = (_: ActionEvent) => addToMeal(foodCombo, portionField, mealListView, nutritionArea)
      }

      val clearMealButton: Button = new Button("Clear Meal") {
        onAction = (_: ActionEvent) => clearMeal(mealListView, nutritionArea)
      }

      val mealControls: HBox = new HBox {
        spacing = 10
        padding = Insets(10)
        children = List(
          new Label("Food:"), foodCombo,
          new Label("Portion:"), portionField,
          addToMealButton, clearMealButton
        )
      }

      content = new VBox {
        padding = Insets(10)
        spacing = 10
        children = List(
          new Label("Meal Planning & Nutritional Analysis") { font = Font.font("Arial",FontWeight.Bold,16) },
          mealControls,
          new HBox {
            spacing = 10
            children = List(
              new VBox {
                spacing = 5
                children = List(
                  new Label("Current Meal") { font = Font.font("Arial",FontWeight.Bold,14) },
                  mealListView
                )
              },
              new VBox {
                spacing = 5
                children = List(
                  new Label("Nutritional Analysis") { font = Font.font("Arial",FontWeight.Bold,14) },
                  nutritionArea
                )
              }
            )
          }
        )
      }
    }
  }

  // Feature 4: Health Reports & Recommendations
  private def createReportsTab(): Tab = {
    new Tab {
      text = "4. Health Reports"
      closable = false

      val reportArea: TextArea = new TextArea {
        editable = false
        prefRowCount = 20
        wrapText = true
      }

      val generateButton: Button = new Button("Generate Health Report") {
        onAction = (_: ActionEvent) => generateHealthReport(reportArea)
      }

      val topFoodsButton: Button = new Button("Show Top 10 Healthiest Foods") {
        onAction = (_: ActionEvent) => showTopHealthiestFoods(reportArea)
      }

      content = new VBox {
        padding = Insets(10)
        spacing = 10
        children = List(
          new Label("Health Reports & Recommendations") { font = Font.font("Arial",FontWeight.Bold,16) },
          new HBox {
            spacing = 10
            children = List(generateButton, topFoodsButton)
          },
          reportArea
        )
      }
    }
  }

  private def addFood(nameField: TextField, categoryCombo: ComboBox[String],
                      caloriesField: TextField, proteinField: TextField,
                      carbsField: TextField, fatField: TextField,
                      listView: ListView[Food]): Unit = {
    try {
      val name = nameField.text.value.trim
      val category = categoryCombo.value.value
      val caloriesText = caloriesField.text.value.trim
      val proteinText = proteinField.text.value.trim
      val carbsText = carbsField.text.value.trim
      val fatText = fatField.text.value.trim

      if (name.nonEmpty && caloriesText.nonEmpty) {
        val calories = caloriesText.toDouble
        val protein = if (proteinText.nonEmpty) proteinText.toDouble else 0.0
        val carbs = if (carbsText.nonEmpty) carbsText.toDouble else 0.0
        val fat = if (fatText.nonEmpty) fatText.toDouble else 0.0

        if (calories >= 0) {
          val nutrition = NutritionData(calories, protein, carbs, fat, 0, 0, 0)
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

          showAlert("Success", s"Added $name to database!\nNow available in all tabs.")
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
    val categories = allFoods.groupBy(_.category)

    val report = s"""
                    |NUTRITRACKPRO - COMPREHENSIVE HEALTH REPORT
                    |============================================
                    |
                    |DATABASE OVERVIEW
                    |================
                    |Total Foods in Database: ${allFoods.size}
                    |Categories: ${categories.keys.mkString(", ")}
                    |
                    |CATEGORY BREAKDOWN
                    |=================
                    |${categories.map { case (category, foods) =>
      s"$category: ${foods.size} items (Avg Health Score: ${f"${foods.map(_.getHealthScore).sum / foods.size}%.2f"})"
    }.mkString("\n")}
                    |
                    |TOP NUTRITIONAL RECOMMENDATIONS
                    |==============================
                    |${foodDatabase.getTopHealthiest(5).zipWithIndex.map { case (food, idx) =>
      s"${idx + 1}. ${food.name} (${food.category}) - Health Score: ${f"${food.getHealthScore}%.2f"}"
    }.mkString("\n")}
                    |
                    |CALORIE DISTRIBUTION
                    |===================
                    |Low Calorie (<50): ${allFoods.count(_.nutritionPer100g.calories < 50)} foods
                    |Medium Calorie (50-200): ${allFoods.count(f => f.nutritionPer100g.calories >= 50 && f.nutritionPer100g.calories <= 200)} foods
                    |High Calorie (>200): ${allFoods.count(_.nutritionPer100g.calories > 200)} foods
                    |
                    |PROTEIN POWERHOUSES (>10g protein per 100g)
                    |==========================================
                    |${allFoods.filter(_.nutritionPer100g.protein > 10).map(f =>
      s"• ${f.name}: ${f"${f.nutritionPer100g.protein}%.1f"}g protein"
    ).mkString("\n")}
                    |
                    |HEALTH RECOMMENDATIONS
                    |=====================
                    |1. Focus on foods with high health scores for optimal nutrition
                    |2. Include variety from all food categories
                    |3. Balance macronutrients (protein, carbs, fats) in your meals
                    |4. Choose whole grains over refined options when possible
                    |5. Organic vegetables provide additional nutritional benefits
                    |
                    |Report generated on: ${java.time.LocalDateTime.now().toString}
    """.stripMargin

    reportArea.text = report
  }

  private def showTopHealthiestFoods(reportArea: TextArea): Unit = {
    val topFoods = foodDatabase.getTopHealthiest(10)

    val report = s"""
                    |TOP 10 HEALTHIEST FOODS IN DATABASE
                    |===================================
                    |
                    |${topFoods.zipWithIndex.map { case (food, idx) =>
      val nutrition = food.nutritionPer100g
      s"""${idx + 1}. ${food.name.toUpperCase} (${food.category})
         |   Health Score: ${f"${food.getHealthScore}%.2f"}
         |   Calories: ${f"${nutrition.calories}%.0f"} | Protein: ${f"${nutrition.protein}%.1f"}g
         |   Description: ${food.getDescription}
         |   Key Benefits: ${if (nutrition.protein > 5) "High Protein " else ""}${if (nutrition.fiber > 2) "High Fiber " else ""}${if (nutrition.calories < 50) "Low Calorie" else ""}
         |""".stripMargin
    }.mkString("\n")}
                    |
                    |HEALTH SCORE EXPLANATION
                    |========================
                    |The health score is calculated based on:
                    |• Protein content (positive factor)
                    |• Fiber content (positive factor)
                    |• Sugar content (negative factor)
                    |• Sodium content (negative factor)
                    |• Additional bonuses for organic/whole foods
                    |
                    |Higher scores indicate more nutritionally dense foods that support
                    |UN Goal 2: Zero Hunger and improved nutrition.
    """.stripMargin

    reportArea.text = report
  }

  private def showAlert(alertTitle: String, message: String): Unit = {
    val alert = new Alert(Alert.AlertType.Information) {
      initOwner(stage)
      title = alertTitle // Avoids name conflict
      headerText = None // Use Option instead of null
      contentText = message
    }
    alert.showAndWait()
  }
}