package com.ningfive.healthapp.ui.screen.ai

import android.graphics.Bitmap
import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.ningfive.healthapp.data.ai.AiScanMode
import com.ningfive.healthapp.data.ai.AiVisionConfig
import com.ningfive.healthapp.data.ai.AiVisionResponseParser
import com.ningfive.healthapp.data.ai.ImagePreprocessor
import com.ningfive.healthapp.data.ai.IngredientsAnalysisResult
import com.ningfive.healthapp.data.ai.MealRecognitionResult
import com.ningfive.healthapp.data.ai.NutritionLabelResult
import com.ningfive.healthapp.data.ai.RecognizedMealItem
import com.ningfive.healthapp.data.ai.RecognizedWorkoutItem
import com.ningfive.healthapp.data.ai.WorkoutRecognitionResult
import com.ningfive.healthapp.data.local.entity.ExerciseCategory
import com.ningfive.healthapp.data.local.entity.ExerciseItemEntity
import com.ningfive.healthapp.data.local.entity.ExerciseSource
import com.ningfive.healthapp.data.local.entity.FoodCategory
import com.ningfive.healthapp.data.local.entity.FoodItemEntity
import com.ningfive.healthapp.data.local.entity.MealType
import com.ningfive.healthapp.di.AppContainer
import com.ningfive.healthapp.domain.calculator.ExerciseAndFastingCalculator
import com.ningfive.healthapp.domain.matcher.CatalogMatcher
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.time.LocalDate
import kotlin.math.roundToInt

data class AiVisionUiState(
    val mode: AiScanMode = AiScanMode.MEAL_CALORIE,
    val selectedImageUri: Uri? = null,
    val previewBitmap: Bitmap? = null,
    val userHint: String = "",
    val targetDate: LocalDate = LocalDate.now(),
    val targetMealType: MealType = MealType.LUNCH,
    val aiConfig: AiVisionConfig = AiVisionConfig(),
    val allFoods: List<FoodItemEntity> = emptyList(),
    val allExercises: List<ExerciseItemEntity> = emptyList(),
    val latestWeightKg: Float = 65f,
    val isAnalyzing: Boolean = false,
    val errorMessage: String? = null,
    val mealResult: MealRecognitionResult? = null,
    val labelResult: NutritionLabelResult? = null,
    val ingredientsResult: IngredientsAnalysisResult? = null,
    val workoutResult: WorkoutRecognitionResult? = null
)

class AiVisionViewModel(private val container: AppContainer) : ViewModel() {

    private val appContext = container.appContext
    private val prefs = container.preferences
    private val visionClient = container.openAiVisionClient
    private val healthRepo = container.healthRepository

    private val _uiState = MutableStateFlow(AiVisionUiState())
    val uiState: StateFlow<AiVisionUiState> = _uiState.asStateFlow()

    init {
        viewModelScope.launch {
            prefs.settingsFlow.collect { settings ->
                _uiState.update {
                    it.copy(
                        aiConfig = settings.aiVisionConfig,
                        latestWeightKg = if (it.latestWeightKg <= 0f) settings.initialWeightKg else it.latestWeightKg
                    )
                }
            }
        }
        viewModelScope.launch {
            healthRepo.observeAllFoods().collect { foods ->
                _uiState.update { it.copy(allFoods = foods) }
            }
        }
        viewModelScope.launch {
            healthRepo.observeAllExercises().collect { exercises ->
                _uiState.update { it.copy(allExercises = exercises) }
            }
        }
        viewModelScope.launch {
            healthRepo.observeLatestWeightRecord().collect { rec ->
                val w = rec?.weightKg
                if (w != null && w > 0f) {
                    _uiState.update { it.copy(latestWeightKg = w) }
                }
            }
        }
    }

    fun prepareSession(mode: AiScanMode, date: LocalDate, mealType: MealType) {
        _uiState.update {
            it.copy(
                mode = mode,
                targetDate = date,
                targetMealType = mealType,
                errorMessage = null
            )
        }
    }

    fun selectMode(mode: AiScanMode) {
        _uiState.update {
            it.copy(
                mode = mode,
                errorMessage = null
            )
        }
    }

    fun updateUserHint(hint: String) {
        _uiState.update { it.copy(userHint = hint) }
    }

    fun updateTargetMealType(mealType: MealType) {
        _uiState.update { it.copy(targetMealType = mealType) }
    }

    fun onImageSelected(uri: Uri) {
        _uiState.update {
            it.copy(
                selectedImageUri = uri,
                errorMessage = null,
                mealResult = null,
                labelResult = null,
                ingredientsResult = null,
                workoutResult = null
            )
        }
        viewModelScope.launch {
            val preview = decodePreviewThumbnail(uri)
            _uiState.update { state ->
                if (state.selectedImageUri == uri) state.copy(previewBitmap = preview) else state
            }
        }
    }

    fun clearImageAndResults() {
        _uiState.update {
            it.copy(
                selectedImageUri = null,
                previewBitmap = null,
                userHint = "",
                errorMessage = null,
                mealResult = null,
                labelResult = null,
                ingredientsResult = null,
                workoutResult = null
            )
        }
    }

    fun analyzeCurrentImage() {
        val snapshot = _uiState.value
        val uri = snapshot.selectedImageUri
        if (uri == null) {
            _uiState.update { it.copy(errorMessage = "请先拍照或从相册选择一张食物/包装/运动截图照片") }
            return
        }
        if (!snapshot.aiConfig.isConfigured) {
            _uiState.update {
                it.copy(errorMessage = "尚未配置 AI 视觉 API Key，请点击上方按钮前往「我的 → AI 视觉识图配置」填写密钥。")
            }
            return
        }

        viewModelScope.launch {
            _uiState.update { it.copy(isAnalyzing = true, errorMessage = null) }

            val maxEdge = if (snapshot.mode == AiScanMode.MEAL_CALORIE) 1024 else 1280
            val encoded = ImagePreprocessor.encodeUriToDataUrl(appContext, uri, maxEdgePx = maxEdge)
            val encodedImg = encoded.getOrElse { err ->
                _uiState.update {
                    it.copy(
                        isAnalyzing = false,
                        errorMessage = "图片预处理失败：${err.localizedMessage ?: "请重新选择图片"}"
                    )
                }
                return@launch
            }

            val apiResult = visionClient.analyzeImage(
                config = snapshot.aiConfig,
                mode = snapshot.mode,
                imageDataUrl = encodedImg.dataUrl,
                userHint = snapshot.userHint
            )

            apiResult.fold(
                onSuccess = { rawReply ->
                    val parseOutcome = runCatching {
                        when (snapshot.mode) {
                            AiScanMode.MEAL_CALORIE -> {
                                val parsed = AiVisionResponseParser.parseMealResult(rawReply)
                                val foods = healthRepo.getAllFoodsSnapshot()
                                val enriched = enrichMealResultWithCatalog(parsed, foods)
                                _uiState.update {
                                    it.copy(
                                        isAnalyzing = false,
                                        mealResult = enriched,
                                        allFoods = foods,
                                        errorMessage = null
                                    )
                                }
                            }
                            AiScanMode.NUTRITION_LABEL -> {
                                val parsed = AiVisionResponseParser.parseNutritionLabelResult(rawReply)
                                val foods = healthRepo.getAllFoodsSnapshot()
                                val hit = CatalogMatcher.matchFood(parsed.productName, parsed.brand, foods)?.food
                                val enriched = if (hit != null) {
                                    parsed.copy(
                                        matchedFoodId = hit.id,
                                        matchedFoodName = hit.name,
                                        matchedFoodIsCustom = hit.isCustom
                                    )
                                } else parsed
                                _uiState.update {
                                    it.copy(
                                        isAnalyzing = false,
                                        labelResult = enriched,
                                        allFoods = foods,
                                        errorMessage = null
                                    )
                                }
                            }
                            AiScanMode.INGREDIENTS -> {
                                val res = AiVisionResponseParser.parseIngredientsResult(rawReply)
                                _uiState.update { it.copy(isAnalyzing = false, ingredientsResult = res, errorMessage = null) }
                            }
                            AiScanMode.WORKOUT_CAPTURE -> {
                                val weight = _uiState.value.latestWeightKg
                                val parsed = AiVisionResponseParser.parseWorkoutResult(rawReply, weight)
                                val exercises = healthRepo.getAllExercisesSnapshot()
                                val enriched = enrichWorkoutResultWithCatalog(parsed, exercises)
                                _uiState.update {
                                    it.copy(
                                        isAnalyzing = false,
                                        workoutResult = enriched,
                                        allExercises = exercises,
                                        errorMessage = null
                                    )
                                }
                            }
                        }
                    }
                    parseOutcome.onFailure { err ->
                        _uiState.update {
                            it.copy(
                                isAnalyzing = false,
                                errorMessage = "结果解析失败：${err.localizedMessage ?: "返回格式异常，请重试"}"
                            )
                        }
                    }
                },
                onFailure = { err ->
                    _uiState.update {
                        it.copy(
                            isAnalyzing = false,
                            errorMessage = err.localizedMessage ?: "AI 识别请求失败，请检查网络与 API 配置"
                        )
                    }
                }
            )
        }
    }

    private fun enrichMealResultWithCatalog(
        parsed: MealRecognitionResult,
        foods: List<FoodItemEntity>
    ): MealRecognitionResult {
        val enrichedItems = parsed.items.map { item ->
            val match = CatalogMatcher.matchFood(item.name, item.brand, foods)
            if (match != null) {
                bindMealItemToCatalogFood(item, match.food, match.reason)
            } else {
                item
            }
        }
        return parsed.copy(items = enrichedItems)
    }

    private fun bindMealItemToCatalogFood(
        item: RecognizedMealItem,
        food: FoodItemEntity,
        reason: String
    ): RecognizedMealItem = item.copy(
        name = food.name,
        brand = food.brand,
        category = FoodCategory.fromName(food.category),
        kcalPer100g = food.kcalPer100g,
        carbsPer100g = food.carbsPer100g,
        proteinPer100g = food.proteinPer100g,
        fatPer100g = food.fatPer100g,
        fiberPer100g = food.fiberPer100g,
        mineralsPer100g = food.mineralsPer100g,
        vitaminsPer100g = food.vitaminsPer100g,
        defaultUnitName = food.defaultUnitName,
        gramsPerUnit = food.gramsPerUnit,
        aliases = food.aliases,
        matchedFoodId = food.id,
        matchedFoodName = food.name,
        matchedFoodIsCustom = food.isCustom,
        matchReason = reason
    )

    private fun enrichWorkoutResultWithCatalog(
        parsed: WorkoutRecognitionResult,
        exercises: List<ExerciseItemEntity>
    ): WorkoutRecognitionResult {
        val enrichedItems = parsed.items.map { item ->
            val match = CatalogMatcher.matchExercise(item.name, exercises)
            if (match != null) {
                bindWorkoutItemToCatalogExercise(item, match.exercise, match.reason)
            } else {
                item
            }
        }
        return parsed.copy(items = enrichedItems)
    }

    private fun bindWorkoutItemToCatalogExercise(
        item: RecognizedWorkoutItem,
        exercise: ExerciseItemEntity,
        reason: String
    ): RecognizedWorkoutItem = item.copy(
        name = exercise.name,
        category = ExerciseCategory.fromName(exercise.category),
        metValue = exercise.metValue,
        matchedExerciseId = exercise.id,
        matchedExerciseName = exercise.name,
        matchedExerciseIsCustom = exercise.isCustom,
        matchReason = reason
    )

    // --- Meal Result Actions ---
    fun toggleMealItemSelected(itemId: String) {
        _uiState.update { state ->
            val current = state.mealResult ?: return@update state
            state.copy(
                mealResult = current.copy(
                    items = current.items.map { item ->
                        if (item.id == itemId) item.copy(selected = !item.selected) else item
                    }
                )
            )
        }
    }

    fun updateMealItemGrams(itemId: String, grams: Float) {
        val safeGrams = grams.coerceIn(5f, 3000f)
        _uiState.update { state ->
            val current = state.mealResult ?: return@update state
            state.copy(
                mealResult = current.copy(
                    items = current.items.map { item ->
                        if (item.id == itemId) item.copy(estimatedGrams = safeGrams) else item
                    }
                )
            )
        }
    }

    fun bindMealItemToFood(itemId: String, food: FoodItemEntity) {
        _uiState.update { state ->
            val current = state.mealResult ?: return@update state
            val reason = if (food.isCustom) "已手动匹配自建库" else "已手动匹配本地库"
            state.copy(
                mealResult = current.copy(
                    items = current.items.map { item ->
                        if (item.id == itemId) bindMealItemToCatalogFood(item, food, reason) else item
                    }
                )
            )
        }
    }

    fun detachMealItemFromCatalog(itemId: String) {
        _uiState.update { state ->
            val current = state.mealResult ?: return@update state
            state.copy(
                mealResult = current.copy(
                    items = current.items.map { item ->
                        if (item.id == itemId) {
                            item.copy(
                                matchedFoodId = null,
                                matchedFoodName = "",
                                matchedFoodIsCustom = false,
                                matchReason = ""
                            )
                        } else item
                    }
                )
            )
        }
    }

    /**
     * Commits selected meal items strictly via local/custom food catalog:
     * 1. Already-matched items use their existing local/custom FoodItemEntity.
     * 2. Unmatched items MUST be passed in [confirmedUnmatchedByItemId] after user confirmation:
     *    if id == 0, first persist into custom food library to get a real foodId > 0, then log!
     */
    fun commitSelectedMealItems(
        confirmedUnmatchedByItemId: Map<String, FoodItemEntity> = emptyMap(),
        onDone: (String) -> Unit
    ) {
        val state = _uiState.value
        val selected = state.mealResult?.items?.filter { it.selected }.orEmpty()
        if (selected.isEmpty()) {
            _uiState.update { it.copy(errorMessage = "请至少勾选一项识别到的食物") }
            return
        }
        viewModelScope.launch {
            var totalKcal = 0f
            var addedCustomCount = 0
            var loggedCount = 0

            for (item in selected) {
                val resolvedFood: FoodItemEntity? = when {
                    item.isMatchedInCatalog -> healthRepo.getFoodById(item.matchedFoodId!!)
                    else -> {
                        val confirmed = confirmedUnmatchedByItemId[item.id]
                        if (confirmed == null) {
                            _uiState.update { it.copy(errorMessage = "尚有未归入自建食物库的项目，请先确认入库后再记录。") }
                            return@launch
                        }
                        if (confirmed.id > 0L) {
                            healthRepo.getFoodById(confirmed.id) ?: confirmed
                        } else {
                            addedCustomCount++
                            healthRepo.saveCustomFoodAndReturn(confirmed)
                        }
                    }
                }
                if (resolvedFood == null || resolvedFood.id <= 0L) continue

                val grams = item.estimatedGrams.coerceAtLeast(1f)
                val unitLabel = "${grams.roundToInt()}克"
                healthRepo.addFoodLogFromItem(
                    date = state.targetDate.toString(),
                    mealType = state.targetMealType,
                    food = resolvedFood,
                    unitName = unitLabel,
                    amount = 1f,
                    grams = grams
                )
                totalKcal += resolvedFood.kcalPer100g * (grams / 100f)
                loggedCount++
            }

            val prefix = if (addedCustomCount > 0) "已将 $addedCustomCount 项新食物归入自建库，并" else "已优先匹配食物库并"
            onDone("${prefix}记入 $loggedCount 项食物（共 ${totalKcal.roundToInt()} 千卡）到${state.targetMealType.label}")
        }
    }

    // --- Workout Result Actions ---
    fun toggleWorkoutItemSelected(itemId: String) {
        _uiState.update { state ->
            val current = state.workoutResult ?: return@update state
            state.copy(
                workoutResult = current.copy(
                    items = current.items.map { item ->
                        if (item.id == itemId) item.copy(selected = !item.selected) else item
                    }
                )
            )
        }
    }

    fun updateWorkoutItemDuration(itemId: String, minutes: Int) {
        val safeMin = minutes.coerceIn(1, 720)
        val weight = _uiState.value.latestWeightKg
        _uiState.update { state ->
            val current = state.workoutResult ?: return@update state
            state.copy(
                workoutResult = current.copy(
                    items = current.items.map { item ->
                        if (item.id == itemId) {
                            val newKcal = ExerciseAndFastingCalculator.calculateExerciseCalories(
                                metValue = item.metValue,
                                weightKg = weight,
                                durationMinutes = safeMin
                            )
                            item.copy(durationMinutes = safeMin, caloriesBurned = newKcal)
                        } else item
                    }
                )
            )
        }
    }

    fun updateWorkoutItemCalories(itemId: String, kcal: Float) {
        val safeKcal = kcal.coerceIn(1f, 10000f)
        _uiState.update { state ->
            val current = state.workoutResult ?: return@update state
            state.copy(
                workoutResult = current.copy(
                    items = current.items.map { item ->
                        if (item.id == itemId) item.copy(caloriesBurned = safeKcal) else item
                    }
                )
            )
        }
    }

    fun bindWorkoutItemToExercise(itemId: String, exercise: ExerciseItemEntity) {
        val weight = _uiState.value.latestWeightKg
        _uiState.update { state ->
            val current = state.workoutResult ?: return@update state
            val reason = if (exercise.isCustom) "已手动匹配自建运动库" else "已手动匹配本地运动库"
            state.copy(
                workoutResult = current.copy(
                    items = current.items.map { item ->
                        if (item.id == itemId) {
                            val updated = bindWorkoutItemToCatalogExercise(item, exercise, reason)
                            if (updated.caloriesBurned <= 0f) {
                                updated.copy(
                                    caloriesBurned = ExerciseAndFastingCalculator.calculateExerciseCalories(
                                        exercise.metValue,
                                        weight,
                                        updated.durationMinutes
                                    )
                                )
                            } else updated
                        } else item
                    }
                )
            )
        }
    }

    fun detachWorkoutItemFromCatalog(itemId: String) {
        _uiState.update { state ->
            val current = state.workoutResult ?: return@update state
            state.copy(
                workoutResult = current.copy(
                    items = current.items.map { item ->
                        if (item.id == itemId) {
                            item.copy(
                                matchedExerciseId = null,
                                matchedExerciseName = "",
                                matchedExerciseIsCustom = false,
                                matchReason = ""
                            )
                        } else item
                    }
                )
            )
        }
    }

    fun commitSelectedWorkoutItems(
        confirmedUnmatchedByItemId: Map<String, ExerciseItemEntity> = emptyMap(),
        onDone: (String) -> Unit
    ) {
        val state = _uiState.value
        val selected = state.workoutResult?.items?.filter { it.selected }.orEmpty()
        if (selected.isEmpty()) {
            _uiState.update { it.copy(errorMessage = "请至少勾选一项识别到的运动") }
            return
        }
        viewModelScope.launch {
            var totalBurn = 0f
            var addedCustomCount = 0
            var loggedCount = 0

            for (item in selected) {
                val resolvedEx: ExerciseItemEntity? = when {
                    item.isMatchedInCatalog -> healthRepo.getExerciseById(item.matchedExerciseId!!)
                    else -> {
                        val confirmed = confirmedUnmatchedByItemId[item.id]
                        if (confirmed == null) {
                            _uiState.update { it.copy(errorMessage = "尚有未归入自建运动库的项目，请先确认入库后再记录。") }
                            return@launch
                        }
                        if (confirmed.id > 0L) {
                            healthRepo.getExerciseById(confirmed.id) ?: confirmed
                        } else {
                            addedCustomCount++
                            healthRepo.saveCustomExerciseAndReturn(confirmed)
                        }
                    }
                }
                if (resolvedEx == null || resolvedEx.id <= 0L) continue

                val kcal = item.caloriesBurned.coerceAtLeast(1f)
                healthRepo.addExerciseLogFromItem(
                    date = state.targetDate.toString(),
                    exercise = resolvedEx,
                    durationMinutes = item.durationMinutes,
                    caloriesBurned = kcal,
                    note = item.note.ifBlank { "AI 识图识别" },
                    source = ExerciseSource.MANUAL
                )
                totalBurn += kcal
                loggedCount++
            }

            val prefix = if (addedCustomCount > 0) "已将 $addedCustomCount 项新运动归入自建运动库，并" else "已优先匹配运动库并"
            onDone("${prefix}记录 $loggedCount 项运动消耗（共 ${totalBurn.roundToInt()} 千卡）")
        }
    }

    // --- Nutrition Label Actions ---
    fun logExistingMatchedLabelFood(
        matchedFoodId: Long,
        servingGrams: Float,
        onDone: (String) -> Unit
    ) {
        val state = _uiState.value
        viewModelScope.launch {
            val food = healthRepo.getFoodById(matchedFoodId)
            if (food == null) {
                _uiState.update { it.copy(errorMessage = "未找到对应库内食物，请改为新建自建食物") }
                return@launch
            }
            val unitGrams = servingGrams.coerceIn(5f, 3000f)
            val unitName = if (unitGrams != 100f) "份" else "100克"
            healthRepo.addFoodLogFromItem(
                date = state.targetDate.toString(),
                mealType = state.targetMealType,
                food = food,
                unitName = unitName,
                amount = 1f,
                grams = unitGrams
            )
            val loggedKcal = (food.kcalPer100g * unitGrams / 100f).roundToInt()
            onDone("已直接关联库内食物「${food.name}」并记入${state.targetMealType.label}（${loggedKcal} 千卡）")
        }
    }

    fun saveLabelFood(
        edited: NutritionLabelResult,
        alsoLogToMeal: Boolean,
        onDone: (String) -> Unit
    ) {
        val state = _uiState.value
        val cleanName = edited.productName.trim().ifBlank { "AI识别食物" }
        val cleanBrand = edited.brand.trim()
        val unitGrams = edited.servingGrams.coerceIn(5f, 3000f)
        val unitName = if (unitGrams != 100f) "份" else "100克"

        viewModelScope.launch {
            val entity = FoodItemEntity(
                name = cleanName,
                category = edited.category.name,
                kcalPer100g = edited.kcalPer100g.coerceAtLeast(0f),
                carbsPer100g = edited.carbsPer100g.coerceAtLeast(0f),
                proteinPer100g = edited.proteinPer100g.coerceAtLeast(0f),
                fatPer100g = edited.fatPer100g.coerceAtLeast(0f),
                fiberPer100g = edited.fiberPer100g.coerceAtLeast(0f),
                mineralsPer100g = edited.mineralsPer100g.coerceAtLeast(0f),
                vitaminsPer100g = edited.vitaminsPer100g.coerceAtLeast(0f),
                defaultUnitName = unitName,
                gramsPerUnit = unitGrams,
                extraUnitsJson = "[]",
                brand = cleanBrand,
                aliases = listOfNotNull(cleanBrand.takeIf { it.isNotBlank() }, "AI识别").joinToString(","),
                ingredientsNote = edited.notes,
                isCustom = true
            )
            val savedEntity = healthRepo.saveCustomFoodAndReturn(entity)
            if (alsoLogToMeal) {
                healthRepo.addFoodLogFromItem(
                    date = state.targetDate.toString(),
                    mealType = state.targetMealType,
                    food = savedEntity,
                    unitName = unitName,
                    amount = 1f,
                    grams = unitGrams
                )
                val loggedKcal = (savedEntity.kcalPer100g * unitGrams / 100f).roundToInt()
                onDone("已将「$cleanName」归入自建食物库并记入${state.targetMealType.label}（${loggedKcal} 千卡）")
            } else {
                onDone("已将「$cleanName」存入自定义食物库，随时可搜索使用")
            }
        }
    }

    fun promoteExtractedNutritionToLabelMode() {
        val extracted = _uiState.value.ingredientsResult?.extractedNutrition ?: return
        val hit = CatalogMatcher.matchFood(extracted.productName, extracted.brand, _uiState.value.allFoods)?.food
        val enriched = if (hit != null) {
            extracted.copy(
                matchedFoodId = hit.id,
                matchedFoodName = hit.name,
                matchedFoodIsCustom = hit.isCustom
            )
        } else extracted
        _uiState.update {
            it.copy(
                mode = AiScanMode.NUTRITION_LABEL,
                labelResult = enriched,
                errorMessage = null
            )
        }
    }

    private suspend fun decodePreviewThumbnail(uri: Uri): Bitmap? =
        ImagePreprocessor.decodeNormalizedBitmap(appContext, uri, maxEdgePx = 720).getOrNull()

    companion object {
        fun factory(container: AppContainer): ViewModelProvider.Factory =
            object : ViewModelProvider.Factory {
                @Suppress("UNCHECKED_CAST")
                override fun <T : ViewModel> create(modelClass: Class<T>): T =
                    AiVisionViewModel(container) as T
            }
    }
}
