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
import com.ningfive.healthapp.data.repository.PreparedWorkoutImport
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
    val syncMessage: String? = null,
    val pendingWorkoutImport: PreparedWorkoutImport? = null
)

@OptIn(ExperimentalCoroutinesApi::class)
class DiaryViewModel(private val container: AppContainer) : ViewModel() {

    private val repo = container.healthRepository
    private val prefs = container.preferences
    private val syncRepo = container.workoutSyncRepository
    private val aiClient = container.openAiVisionClient

    private val selectedDateFlow = MutableStateFlow(LocalDate.now())
    private val messageFlow = MutableStateFlow<String?>(null)
    private val pendingWorkoutImportFlow = MutableStateFlow<PreparedWorkoutImport?>(null)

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

    private val transientBundleFlow = combine(
        messageFlow,
        pendingWorkoutImportFlow
    ) { msg, pendingImport -> msg to pendingImport }

    val uiState: StateFlow<DiaryUiState> = combine(
        dayRecordsFlow,
        weekSummaryFlow,
        prefs.settingsFlow,
        catalogsFlow,
        transientBundleFlow
    ) { day, week, settings, catalog, transient ->
        val (message, pendingImport) = transient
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
            syncMessage = message,
            pendingWorkoutImport = pendingImport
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

    fun confirmQuickCustomFoodAndLog(
        date: LocalDate,
        mealType: MealType,
        candidate: FoodItemEntity,
        grams: Float
    ) {
        viewModelScope.launch {
            val saved = repo.saveCustomFoodAndReturn(candidate)
            val safeGrams = grams.coerceAtLeast(1f)
            repo.addFoodLogFromItem(
                date = date.toString(),
                mealType = mealType,
                food = saved,
                unitName = saved.defaultUnitName.ifBlank { "份" },
                amount = 1f,
                grams = safeGrams
            )
            messageFlow.value = "已将「${saved.name}」归入自建食物库并记入${mealType.label}"
        }
    }

    suspend fun analyzeFoodByText(description: String): Result<AiGeneratedFoodResult> =
        aiClient.analyzeFoodByText(uiState.value.settings.aiVisionConfig, description)

    suspend fun analyzeExerciseByText(description: String): Result<AiGeneratedExerciseResult> =
        aiClient.analyzeExerciseByText(uiState.value.settings.aiVisionConfig, description)

    suspend fun saveCustomFoodEntityAndReturn(item: FoodItemEntity): FoodItemEntity {
        val saved = repo.saveCustomFoodAndReturn(item)
        messageFlow.value = "已将「${saved.name}」加入自建食物库"
        return saved
    }

    suspend fun saveCustomExerciseEntityAndReturn(item: ExerciseItemEntity): ExerciseItemEntity {
        val saved = repo.saveCustomExerciseAndReturn(item)
        messageFlow.value = "已将「${saved.name}」加入自建运动库"
        return saved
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
        exerciseItem: ExerciseItemEntity,
        durationMinutes: Int,
        caloriesBurned: Float,
        note: String
    ) {
        viewModelScope.launch {
            repo.addExerciseLogFromItem(
                date = date.toString(),
                exercise = exerciseItem,
                durationMinutes = durationMinutes,
                caloriesBurned = caloriesBurned,
                note = note,
                source = ExerciseSource.MANUAL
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
            val result = runCatching { syncRepo.prepareWorkoutFileImport(xmlContent) }
            result.fold(
                onSuccess = { prepared ->
                    when {
                        prepared.totalRecords == 0 -> {
                            messageFlow.value = "未在文件中识别到有效 .tcx / .gpx 运动记录"
                        }
                        prepared.needsLibraryConfirmation -> {
                            pendingWorkoutImportFlow.value = prepared
                        }
                        else -> {
                            val (ins, upd) = syncRepo.commitPreparedWorkoutImport(prepared, emptyMap())
                            messageFlow.value = "已匹配运动库并导入：新增 $ins 条，更新 $upd 条"
                        }
                    }
                },
                onFailure = {
                    messageFlow.value = "运动文件解析失败：${it.localizedMessage ?: "格式不支持"}"
                }
            )
        }
    }

    fun confirmPendingWorkoutImport(confirmedBySourceSport: Map<String, ExerciseItemEntity>) {
        val pending = pendingWorkoutImportFlow.value ?: return
        pendingWorkoutImportFlow.value = null
        viewModelScope.launch {
            val res = runCatching { syncRepo.commitPreparedWorkoutImport(pending, confirmedBySourceSport) }
            val newCustomCount = confirmedBySourceSport.values.count { it.id <= 0L }
            messageFlow.value = res.fold(
                onSuccess = { (ins, upd) ->
                    val prefix = if (newCustomCount > 0) "已将 $newCustomCount 项运动归入自建运动库并导入" else "运动文件导入成功"
                    "$prefix：新增 $ins 条，更新 $upd 条"
                },
                onFailure = { "运动文件导入失败：${it.localizedMessage ?: "保存异常"}" }
            )
        }
    }

    fun dismissPendingWorkoutImport() {
        pendingWorkoutImportFlow.value = null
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
