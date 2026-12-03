package com.ningfive.healthapp.ui.screen.diary

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.ningfive.healthapp.data.ai.AiGeneratedExerciseResult
import com.ningfive.healthapp.data.ai.AiGeneratedFoodResult
import com.ningfive.healthapp.data.local.entity.ExerciseCategory
import com.ningfive.healthapp.data.local.entity.ExerciseItemEntity
import com.ningfive.healthapp.data.local.entity.ExerciseLogEntity
import com.ningfive.healthapp.data.local.entity.ExerciseSource
import com.ningfive.healthapp.data.local.entity.FastingSessionEntity
import com.ningfive.healthapp.data.local.entity.FoodCategory
import com.ningfive.healthapp.data.local.entity.FoodItemEntity
import com.ningfive.healthapp.data.local.entity.FoodLogEntity
import com.ningfive.healthapp.data.local.entity.MealType
import com.ningfive.healthapp.data.local.entity.WaterLogEntity
import com.ningfive.healthapp.di.AppContainer
import com.ningfive.healthapp.domain.calculator.CalorieCalculator
import com.ningfive.healthapp.domain.model.NutritionItemBreakdown
import com.ningfive.healthapp.domain.model.NutritionTotals
import com.ningfive.healthapp.domain.model.UserProfileSettings
import com.ningfive.healthapp.ui.components.WeekDaySummary
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.temporal.TemporalAdjusters

data class DiaryUiState(
    val selectedDate: LocalDate = LocalDate.now(),
    val weekDays: List<WeekDaySummary> = emptyList(),
    val settings: UserProfileSettings = UserProfileSettings(),
    val foodLogs: List<FoodLogEntity> = emptyList(),
    val exerciseLogs: List<ExerciseLogEntity> = emptyList(),
    val waterLogs: List<WaterLogEntity> = emptyList(),
    val waterTotalMl: Int = 0,
    val nutritionTotals: NutritionTotals = NutritionTotals(),
    val nutritionBreakdown: List<NutritionItemBreakdown> = emptyList(),
    val totalBurnedKcal: Float = 0f,
    val remainingKcal: Float = 1800f,
    val netKcal: Float = 0f,
    val latestWeightKg: Float = 75f,
    val allFoods: List<FoodItemEntity> = emptyList(),
    val allExercises: List<ExerciseItemEntity> = emptyList(),
    val activeFasting: FastingSessionEntity? = null,
    val syncMessage: String? = null
)

@OptIn(ExperimentalCoroutinesApi::class)
class DiaryViewModel(private val container: AppContainer) : ViewModel() {

    private val repo = container.healthRepository
    private val prefs = container.preferences
    private val syncRepo = container.workoutSyncRepository
    private val aiClient = container.openAiVisionClient

    private val selectedDateFlow = MutableStateFlow(LocalDate.now())
    private val messageFlow = MutableStateFlow<String?>(null)

    init {
        viewModelScope.launch {
            repo.ensureSeedData()
        }
    }

    private val weekSummaryFlow = selectedDateFlow.flatMapLatest { date ->
        val monday = date.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY))
        val sunday = monday.plusDays(6)
        repo.observeDailyCaloriesBetween(monday.toString(), sunday.toString()).combine(
            MutableStateFlow(monday)
        ) { tuples, mon ->
            val map = tuples.associate { it.date to it.total }
            (0..6).map { offset ->
                val d = mon.plusDays(offset.toLong())
                WeekDaySummary(d, map[d.toString()] ?: 0f)
            }
        }
    }

    private val dayRecordsFlow = selectedDateFlow.flatMapLatest { date ->
        val iso = date.toString()
        combine(
            repo.observeFoodLogsByDate(iso),
            repo.observeExerciseLogsByDate(iso),
            repo.observeWaterLogsByDate(iso),
            repo.observeWaterTotalByDate(iso)
        ) { foods, exercises, waters, waterTotal ->
            DayBundle(date, foods, exercises, waters, waterTotal)
        }
    }

    private val catalogsFlow = combine(
        repo.observeAllFoods(),
        repo.observeAllExercises(),
        repo.observeLatestWeightRecord(),
        repo.observeActiveFasting()
    ) { foods, exercises, latestWeight, activeFast ->
        CatalogBundle(foods, exercises, latestWeight?.weightKg, activeFast)
    }

    val uiState: StateFlow<DiaryUiState> = combine(
        dayRecordsFlow,
        weekSummaryFlow,
        prefs.settingsFlow,
        catalogsFlow,
        messageFlow
    ) { day, week, settings, catalog, message ->
        val totals = CalorieCalculator.aggregateFoodLogs(day.foods)
        val breakdown = CalorieCalculator.buildNutritionBreakdown(totals, settings.nutritionTargets)
        val burn = day.exercises.sumOf { it.caloriesBurned.toDouble() }.toFloat()
        val effectiveBudget = settings.nutritionTargets.dailyCalorieBudget +
            if (settings.includeExerciseInBudget) burn else 0f
        val remaining = effectiveBudget - totals.calories
        val net = totals.calories - burn

        DiaryUiState(
            selectedDate = day.date,
            weekDays = week,
            settings = settings,
            foodLogs = day.foods,
            exerciseLogs = day.exercises,
            waterLogs = day.waters,
            waterTotalMl = day.waterTotal,
            nutritionTotals = totals,
            nutritionBreakdown = breakdown,
            totalBurnedKcal = burn,
            remainingKcal = remaining,
            netKcal = net,
            latestWeightKg = catalog.latestWeightKg ?: settings.initialWeightKg,
            allFoods = catalog.foods,
            allExercises = catalog.exercises,
            activeFasting = catalog.activeFast,
            syncMessage = message
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), DiaryUiState())

    fun selectDate(date: LocalDate) {
        selectedDateFlow.value = date
    }

    fun shiftWeek(weeks: Int) {
        selectedDateFlow.value = selectedDateFlow.value.plusWeeks(weeks.toLong())
    }

    fun jumpToday() {
        selectedDateFlow.value = LocalDate.now()
    }

    fun addFoodFromCatalog(
        date: LocalDate,
        mealType: MealType,
        food: FoodItemEntity,
        unitName: String,
        amount: Float,
        grams: Float
    ) {
        viewModelScope.launch {
            repo.addFoodLogFromItem(date.toString(), mealType, food, unitName, amount, grams)
        }
    }

    fun updateFoodLogPortion(
        existing: FoodLogEntity,
        food: FoodItemEntity,
        date: LocalDate,
        mealType: MealType,
        unitName: String,
        amount: Float,
        grams: Float
    ) {
        viewModelScope.launch {
            val n = CalorieCalculator.calculateNutrientsForGrams(food, grams)
            repo.updateFoodLog(
                existing.copy(
                    date = date.toString(),
                    mealType = mealType.name,
                    unitName = unitName,
                    amount = amount,
                    grams = grams,
                    calories = n.calories,
                    carbs = n.carbs,
                    protein = n.protein,
                    fat = n.fat,
                    fiber = n.fiber,
                    minerals = n.minerals,
                    vitamins = n.vitamins
                )
            )
        }
    }

    fun addQuickManualFood(
        date: LocalDate,
        mealType: MealType,
        name: String,
        calories: Float,
        carbs: Float,
        protein: Float,
        fat: Float,
        fiber: Float,
        minerals: Float,
        vitamins: Float
    ) {
        viewModelScope.launch {
            repo.addManualFoodLog(
                FoodLogEntity(
                    date = date.toString(),
                    mealType = mealType.name,
                    foodId = null,
                    foodName = name.trim().ifBlank { "快捷记录" },
                    unitName = "份",
                    amount = 1f,
                    grams = 100f,
                    calories = calories.coerceAtLeast(0f),
                    carbs = carbs.coerceAtLeast(0f),
                    protein = protein.coerceAtLeast(0f),
                    fat = fat.coerceAtLeast(0f),
                    fiber = fiber.coerceAtLeast(0f),
                    minerals = minerals.coerceAtLeast(0f),
                    vitamins = vitamins.coerceAtLeast(0f)
                )
            )
        }
    }

    fun createCustomFood(
        name: String,
        category: FoodCategory,
        kcalPer100g: Float,
        carbsPer100g: Float,
        proteinPer100g: Float,
        fatPer100g: Float,
        fiberPer100g: Float,
        mineralsPer100g: Float,
        vitaminsPer100g: Float,
        unitName: String,
        gramsPerUnit: Float
    ) {
        viewModelScope.launch {
            repo.saveCustomFood(
                FoodItemEntity(
                    name = name.trim(),
                    category = category.name,
                    kcalPer100g = kcalPer100g.coerceAtLeast(0f),
                    carbsPer100g = carbsPer100g.coerceAtLeast(0f),
                    proteinPer100g = proteinPer100g.coerceAtLeast(0f),
                    fatPer100g = fatPer100g.coerceAtLeast(0f),
                    fiberPer100g = fiberPer100g.coerceAtLeast(0f),
                    mineralsPer100g = mineralsPer100g.coerceAtLeast(0f),
                    vitaminsPer100g = vitaminsPer100g.coerceAtLeast(0f),
                    defaultUnitName = unitName.trim().ifBlank { "份" },
                    gramsPerUnit = gramsPerUnit.coerceAtLeast(1f),
                    isCustom = true
                )
            )
        }
    }

    suspend fun analyzeFoodByText(description: String): Result<AiGeneratedFoodResult> =
        aiClient.analyzeFoodByText(uiState.value.settings.aiVisionConfig, description)

    suspend fun analyzeExerciseByText(description: String): Result<AiGeneratedExerciseResult> =
        aiClient.analyzeExerciseByText(uiState.value.settings.aiVisionConfig, description)

    fun saveCustomFoodEntity(item: FoodItemEntity) {
        viewModelScope.launch {
            repo.saveCustomFood(item.copy(id = 0, isCustom = true))
            messageFlow.value = "已将「${item.name.trim()}」加入本地食物库"
        }
    }

    fun saveCustomExerciseEntity(item: ExerciseItemEntity) {
        viewModelScope.launch {
            repo.saveCustomExercise(item.copy(id = 0, isCustom = true))
            messageFlow.value = "已将「${item.name.trim()}」加入本地运动库"
        }
    }

    fun toggleFavoriteFood(food: FoodItemEntity) {
        viewModelScope.launch {
            repo.toggleFavoriteFood(food.id, food.isFavorite)
            messageFlow.value = if (!food.isFavorite) "已收藏「${food.name}」" else "已取消收藏「${food.name}」"
        }
    }

    fun deleteFoodLog(id: Long) {
        viewModelScope.launch { repo.deleteFoodLog(id) }
    }

    fun copyMealToToday(mealLogs: List<FoodLogEntity>, mealType: MealType) {
        viewModelScope.launch {
            repo.copyMealToDate(mealLogs, LocalDate.now().toString(), mealType)
            messageFlow.value = "已将${mealType.label}复制到今天"
        }
    }

    fun addExerciseLog(
        date: LocalDate,
        exerciseItem: ExerciseItemEntity?,
        name: String,
        durationMinutes: Int,
        caloriesBurned: Float,
        note: String
    ) {
        viewModelScope.launch {
            repo.addExerciseLog(
                ExerciseLogEntity(
                    date = date.toString(),
                    exerciseId = exerciseItem?.id,
                    exerciseName = name.trim().ifBlank { exerciseItem?.name ?: "运动记录" },
                    durationMinutes = durationMinutes.coerceAtLeast(1),
                    caloriesBurned = caloriesBurned.coerceAtLeast(0f),
                    externalSource = ExerciseSource.MANUAL,
                    note = note.trim()
                )
            )
        }
    }

    fun createCustomExercise(name: String, category: ExerciseCategory, metValue: Float) {
        viewModelScope.launch {
            repo.saveCustomExercise(
                ExerciseItemEntity(
                    name = name.trim(),
                    category = category.name,
                    metValue = metValue.coerceAtLeast(1f),
                    isCustom = true
                )
            )
        }
    }

    fun deleteExerciseLog(id: Long) {
        viewModelScope.launch { repo.deleteExerciseLog(id) }
    }

    fun addWater(amountMl: Int, drinkType: String) {
        viewModelScope.launch {
            repo.addWaterLog(selectedDateFlow.value.toString(), amountMl.coerceAtLeast(1), drinkType)
        }
    }

    fun deleteWater(id: Long) {
        viewModelScope.launch { repo.deleteWaterLog(id) }
    }

    fun importWorkoutXml(xmlContent: String) {
        viewModelScope.launch {
            val result = runCatching { syncRepo.importFromWorkoutFile(xmlContent) }
            messageFlow.value = result.fold(
                onSuccess = { (ins, upd) ->
                    if (ins == 0 && upd == 0) "未在文件中识别到有效 .tcx / .gpx 运动记录"
                    else "运动文件导入成功：新增 $ins 条，更新 $upd 条"
                },
                onFailure = { "运动文件解析失败：${it.localizedMessage ?: "格式不支持"}" }
            )
        }
    }

    fun clearSyncMessage() {
        messageFlow.value = null
    }

    fun showMessage(msg: String) {
        messageFlow.value = msg
    }

    suspend fun findFoodForLog(log: FoodLogEntity): FoodItemEntity {
        log.foodId?.let { id ->
            repo.getFoodById(id)?.let { return it }
        }
        val ratio = if (log.grams > 0f) 100f / log.grams else 1f
        return FoodItemEntity(
            id = log.foodId ?: 0L,
            name = log.foodName,
            category = FoodCategory.HOME_DISH.name,
            kcalPer100g = log.calories * ratio,
            carbsPer100g = log.carbs * ratio,
            proteinPer100g = log.protein * ratio,
            fatPer100g = log.fat * ratio,
            fiberPer100g = log.fiber * ratio,
            mineralsPer100g = log.minerals * ratio,
            vitaminsPer100g = log.vitamins * ratio,
            defaultUnitName = log.unitName,
            gramsPerUnit = if (log.amount > 0f) log.grams / log.amount else 100f
        )
    }

    private data class DayBundle(
        val date: LocalDate,
        val foods: List<FoodLogEntity>,
        val exercises: List<ExerciseLogEntity>,
        val waters: List<WaterLogEntity>,
        val waterTotal: Int
    )

    private data class CatalogBundle(
        val foods: List<FoodItemEntity>,
        val exercises: List<ExerciseItemEntity>,
        val latestWeightKg: Float?,
        val activeFast: FastingSessionEntity?
    )

    companion object {
        fun factory(container: AppContainer): ViewModelProvider.Factory =
            object : ViewModelProvider.Factory {
                @Suppress("UNCHECKED_CAST")
                override fun <T : ViewModel> create(modelClass: Class<T>): T =
                    DiaryViewModel(container) as T
            }
    }
}
