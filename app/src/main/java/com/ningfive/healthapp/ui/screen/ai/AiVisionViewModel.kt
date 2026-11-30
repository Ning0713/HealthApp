package com.ningfive.healthapp.ui.screen.ai

import android.graphics.Bitmap
import android.graphics.BitmapFactory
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
import com.ningfive.healthapp.data.local.entity.FoodItemEntity
import com.ningfive.healthapp.data.local.entity.FoodLogEntity
import com.ningfive.healthapp.data.local.entity.MealType
import com.ningfive.healthapp.di.AppContainer
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.time.LocalDate
import kotlin.math.max
import kotlin.math.roundToInt

data class AiVisionUiState(
    val mode: AiScanMode = AiScanMode.MEAL_CALORIE,
    val selectedImageUri: Uri? = null,
    val previewBitmap: Bitmap? = null,
    val userHint: String = "",
    val targetDate: LocalDate = LocalDate.now(),
    val targetMealType: MealType = MealType.LUNCH,
    val aiConfig: AiVisionConfig = AiVisionConfig(),
    val isAnalyzing: Boolean = false,
    val errorMessage: String? = null,
    val mealResult: MealRecognitionResult? = null,
    val labelResult: NutritionLabelResult? = null,
    val ingredientsResult: IngredientsAnalysisResult? = null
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
                _uiState.update { it.copy(aiConfig = settings.aiVisionConfig) }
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
                ingredientsResult = null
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
                ingredientsResult = null
            )
        }
    }

    fun analyzeCurrentImage() {
        val snapshot = _uiState.value
        val uri = snapshot.selectedImageUri
        if (uri == null) {
            _uiState.update { it.copy(errorMessage = "请先拍照或从相册选择一张食物/包装照片") }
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
                                val res = AiVisionResponseParser.parseMealResult(rawReply)
                                _uiState.update { it.copy(isAnalyzing = false, mealResult = res, errorMessage = null) }
                            }
                            AiScanMode.NUTRITION_LABEL -> {
                                val res = AiVisionResponseParser.parseNutritionLabelResult(rawReply)
                                _uiState.update { it.copy(isAnalyzing = false, labelResult = res, errorMessage = null) }
                            }
                            AiScanMode.INGREDIENTS -> {
                                val res = AiVisionResponseParser.parseIngredientsResult(rawReply)
                                _uiState.update { it.copy(isAnalyzing = false, ingredientsResult = res, errorMessage = null) }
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

    fun commitSelectedMealItems(onDone: (String) -> Unit) {
        val state = _uiState.value
        val selected = state.mealResult?.items?.filter { it.selected }.orEmpty()
        if (selected.isEmpty()) {
            _uiState.update { it.copy(errorMessage = "请至少勾选一项识别到的食物") }
            return
        }
        viewModelScope.launch {
            var totalKcal = 0f
            for (item in selected) {
                val displayName = if (item.brand.isNotBlank() && !item.name.contains(item.brand)) {
                    "${item.brand}·${item.name}"
                } else {
                    item.name
                }
                totalKcal += item.totalKcal
                healthRepo.addManualFoodLog(
                    FoodLogEntity(
                        date = state.targetDate.toString(),
                        mealType = state.targetMealType.name,
                        foodId = null,
                        foodName = displayName,
                        unitName = "${item.estimatedGrams.roundToInt()}克",
                        amount = 1f,
                        grams = item.estimatedGrams,
                        calories = item.totalKcal,
                        carbs = item.totalCarbs,
                        protein = item.totalProtein,
                        fat = item.totalFat,
                        fiber = item.totalFiber,
                        minerals = item.totalMinerals,
                        vitamins = item.totalVitamins
                    )
                )
            }
            onDone("AI 已记入 ${selected.size} 项食物（共 ${totalKcal.roundToInt()} 千卡）到${state.targetMealType.label}")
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
            val newId = healthRepo.saveCustomFood(entity)
            val savedEntity = entity.copy(id = newId)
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
                onDone("已将「$cleanName」存入食物库并记入${state.targetMealType.label}（${loggedKcal} 千卡）")
            } else {
                onDone("已将「$cleanName」存入自定义食物库，随时可搜索使用")
            }
        }
    }

    fun promoteExtractedNutritionToLabelMode() {
        val extracted = _uiState.value.ingredientsResult?.extractedNutrition ?: return
        _uiState.update {
            it.copy(
                mode = AiScanMode.NUTRITION_LABEL,
                labelResult = extracted,
                errorMessage = null
            )
        }
    }

    private suspend fun decodePreviewThumbnail(uri: Uri): Bitmap? = withContext(Dispatchers.IO) {
        runCatching {
            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            appContext.contentResolver.openInputStream(uri)?.use {
                BitmapFactory.decodeStream(it, null, bounds)
            }
            var sample = 1
            while (max(bounds.outWidth / sample, bounds.outHeight / sample) > 720) {
                sample *= 2
            }
            val opts = BitmapFactory.Options().apply { inSampleSize = sample }
            appContext.contentResolver.openInputStream(uri)?.use {
                BitmapFactory.decodeStream(it, null, opts)
            }
        }.getOrNull()
    }

    companion object {
        fun factory(container: AppContainer): ViewModelProvider.Factory =
            object : ViewModelProvider.Factory {
                @Suppress("UNCHECKED_CAST")
                override fun <T : ViewModel> create(modelClass: Class<T>): T =
                    AiVisionViewModel(container) as T
            }
    }
}
