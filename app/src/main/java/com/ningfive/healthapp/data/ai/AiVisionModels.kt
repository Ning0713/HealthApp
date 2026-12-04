package com.ningfive.healthapp.data.ai

import com.ningfive.healthapp.data.local.entity.ExerciseCategory
import com.ningfive.healthapp.data.local.entity.FoodCategory
import kotlinx.serialization.Serializable

enum class AiProviderPreset(
    val displayName: String,
    val shortName: String,
    val defaultBaseUrl: String,
    val defaultModel: String,
    val tip: String
) {
    DEEPSEEK(
        displayName = "DeepSeek 官方（推荐）",
        shortName = "DeepSeek",
        defaultBaseUrl = "https://api.deepseek.com",
        defaultModel = "deepseek-flash",
        tip = "默认接入 deepseek-flash（路由至 DeepSeek-V4/V4.1 Flash 原生多模态视觉模型），也可手动改填最新视觉模型 ID。"
    ),
    QWEN_DASHSCOPE(
        displayName = "通义千问（阿里云百炼）",
        shortName = "通义千问",
        defaultBaseUrl = "https://dashscope.aliyuncs.com/compatible-mode/v1",
        defaultModel = "qwen2.5-vl-72b-instruct",
        tip = "阿里云百炼 OpenAI 兼容模式，也可改填 qwen-vl-max / qwen-vl-plus。"
    ),
    ZHIPU_GLM(
        displayName = "智谱 BigModel（GLM-4V）",
        shortName = "智谱 GLM",
        defaultBaseUrl = "https://open.bigmodel.cn/api/paas/v4",
        defaultModel = "glm-4v-flash",
        tip = "glm-4v-flash 轻量高速，也可改填 glm-4v-plus。"
    ),
    SILICONFLOW(
        displayName = "硅基流动（SiliconFlow）",
        shortName = "硅基流动",
        defaultBaseUrl = "https://api.siliconflow.cn/v1",
        defaultModel = "Qwen/Qwen2.5-VL-72B-Instruct",
        tip = "支持多家开源多模态视觉模型，可按控制台模型名自由填写。"
    ),
    VOLCENGINE_DOUBAO(
        displayName = "火山引擎豆包（Ark）",
        shortName = "豆包视觉",
        defaultBaseUrl = "https://ark.cn-beijing.volces.com/api/v3",
        defaultModel = "doubao-1-5-vision-pro-32k-250115",
        tip = "如使用方舟推理接入点，可将模型名替换为你的 ep-xxx 接入点 ID。"
    ),
    OPENAI(
        displayName = "OpenAI",
        shortName = "OpenAI",
        defaultBaseUrl = "https://api.openai.com/v1",
        defaultModel = "gpt-4o-mini",
        tip = "OpenAI 官方多模态视觉接口，支持 gpt-4o-mini / gpt-4o。"
    ),
    GEMINI(
        displayName = "Google Gemini",
        shortName = "Gemini",
        defaultBaseUrl = "https://generativelanguage.googleapis.com/v1beta/openai",
        defaultModel = "gemini-2.5-flash",
        tip = "Gemini OpenAI 兼容接口，原生支持高速图片识别。"
    ),
    CUSTOM(
        displayName = "自定义兼容接口",
        shortName = "自定义",
        defaultBaseUrl = "https://api.deepseek.com",
        defaultModel = "deepseek-flash",
        tip = "支持任何兼容 OpenAI /chat/completions 多模态图片格式的网关或自建服务。"
    );

    companion object {
        fun fromId(id: String?): AiProviderPreset =
            entries.firstOrNull { it.name.equals(id, ignoreCase = true) } ?: DEEPSEEK
    }
}

@Serializable
data class AiVisionConfig(
    val providerId: String = AiProviderPreset.DEEPSEEK.name,
    val baseUrl: String = AiProviderPreset.DEEPSEEK.defaultBaseUrl,
    val apiKey: String = "",
    val modelName: String = AiProviderPreset.DEEPSEEK.defaultModel
) {
    val isConfigured: Boolean
        get() = apiKey.isNotBlank() && baseUrl.isNotBlank() && modelName.isNotBlank()

    val providerPreset: AiProviderPreset
        get() = AiProviderPreset.fromId(providerId)

    fun scrubbedForBackup(): AiVisionConfig = copy(apiKey = "")
}

enum class AiScanMode(
    val title: String,
    val shortTitle: String,
    val subtitle: String,
    val hintPlaceholder: String
) {
    MEAL_CALORIE(
        title = "拍照识热量",
        shortTitle = "识热量",
        subtitle = "识别餐盘/外卖食物与估算重量，一键批量记录本餐热量与六维营养",
        hintPlaceholder = "补充说明（选填，如：米饭只吃一半、无糖去冰、塔斯汀鸡腿堡）"
    ),
    NUTRITION_LABEL(
        title = "营养成分表",
        shortTitle = "成分表",
        subtitle = "识别食品包装营养成分表，自动换算千焦→千卡并一键存入食物库",
        hintPlaceholder = "补充说明（选填，如：产品名、整包净含量 85g）"
    ),
    INGREDIENTS(
        title = "配料表分析",
        shortTitle = "配料表",
        subtitle = "解读配料顺序，识别隐形糖、反式脂肪、高钠与食品添加剂并给出评分",
        hintPlaceholder = "补充说明（选填，如：控糖期/减脂期/儿童能否食用）"
    ),
    WORKOUT_CAPTURE(
        title = "拍照识运动",
        shortTitle = "识运动",
        subtitle = "识别跑步机面板、运动手表或健身App截图中的运动类型、时长与消耗，优先匹配运动库后记录",
        hintPlaceholder = "补充说明（选填，如：坡度12爬坡快走、羽毛球双打）"
    )
}

data class RecognizedMealItem(
    val id: String,
    val name: String,
    val brand: String = "",
    val category: FoodCategory = FoodCategory.HOME_DISH,
    val estimatedGrams: Float,
    val unitName: String = "份",
    val amount: Float = 1f,
    val kcalPer100g: Float,
    val carbsPer100g: Float,
    val proteinPer100g: Float,
    val fatPer100g: Float,
    val fiberPer100g: Float,
    val mineralsPer100g: Float,
    val vitaminsPer100g: Float,
    val confidence: String = "中",
    val note: String = "",
    val selected: Boolean = true,
    val defaultUnitName: String = "份",
    val gramsPerUnit: Float = 100f,
    val aliases: String = "",
    val matchedFoodId: Long? = null,
    val matchedFoodName: String = "",
    val matchedFoodIsCustom: Boolean = false,
    val matchReason: String = ""
) {
    val isMatchedInCatalog: Boolean get() = matchedFoodId != null && matchedFoodId > 0L
    private val factor: Float get() = (estimatedGrams.coerceAtLeast(0f)) / 100f
    val totalKcal: Float get() = kcalPer100g * factor
    val totalCarbs: Float get() = carbsPer100g * factor
    val totalProtein: Float get() = proteinPer100g * factor
    val totalFat: Float get() = fatPer100g * factor
    val totalFiber: Float get() = fiberPer100g * factor
    val totalMinerals: Float get() = mineralsPer100g * factor
    val totalVitamins: Float get() = vitaminsPer100g * factor
}

data class MealRecognitionResult(
    val summary: String,
    val items: List<RecognizedMealItem>,
    val rawReply: String = ""
)

data class RecognizedWorkoutItem(
    val id: String,
    val name: String,
    val category: ExerciseCategory = ExerciseCategory.CARDIO,
    val durationMinutes: Int,
    val caloriesBurned: Float,
    val metValue: Float,
    val note: String = "",
    val selected: Boolean = true,
    val matchedExerciseId: Long? = null,
    val matchedExerciseName: String = "",
    val matchedExerciseIsCustom: Boolean = false,
    val matchReason: String = ""
) {
    val isMatchedInCatalog: Boolean get() = matchedExerciseId != null && matchedExerciseId > 0L
}

data class WorkoutRecognitionResult(
    val summary: String,
    val items: List<RecognizedWorkoutItem>,
    val rawReply: String = ""
)

data class NutritionLabelResult(
    val productName: String,
    val brand: String = "",
    val category: FoodCategory = FoodCategory.SNACK_NUT,
    val basisType: String = "per_100g",
    val servingGrams: Float = 100f,
    val rawEnergyValue: Float = 0f,
    val rawEnergyUnit: String = "kJ",
    val kcalPer100g: Float,
    val carbsPer100g: Float,
    val proteinPer100g: Float,
    val fatPer100g: Float,
    val fiberPer100g: Float,
    val sodiumMgPer100g: Float,
    val mineralsPer100g: Float,
    val vitaminsPer100g: Float,
    val convertedFromKj: Boolean = false,
    val normalizedFromServing: Boolean = false,
    val notes: String = "",
    val rawReply: String = "",
    val matchedFoodId: Long? = null,
    val matchedFoodName: String = "",
    val matchedFoodIsCustom: Boolean = false
)

enum class HealthGrade(val label: String, val badgeText: String) {
    GREEN("推荐食用", "绿灯 · 干净配料"),
    YELLOW("适量食用", "黄灯 · 注意控制"),
    RED("谨慎少吃", "红灯 · 较高风险");

    companion object {
        fun fromStringOrScore(raw: String?, score: Int): HealthGrade {
            val normalized = raw?.trim()?.uppercase().orEmpty()
            return when {
                normalized in setOf("GREEN", "绿", "绿灯", "推荐", "A") -> GREEN
                normalized in setOf("YELLOW", "黄", "黄灯", "适量", "B") -> YELLOW
                normalized in setOf("RED", "红", "红灯", "谨慎", "C", "D") -> RED
                score >= 75 -> GREEN
                score >= 45 -> YELLOW
                else -> RED
            }
        }
    }
}

data class IngredientsRiskAlert(
    val tag: String,
    val level: String,
    val detail: String
)

data class IngredientsAnalysisResult(
    val productName: String,
    val brand: String = "",
    val healthScore: Int,
    val grade: HealthGrade,
    val highlights: List<String>,
    val riskAlerts: List<IngredientsRiskAlert>,
    val mainIngredients: List<String>,
    val ingredientSummary: String,
    val advice: String,
    val extractedNutrition: NutritionLabelResult? = null,
    val rawReply: String = ""
)

data class AiGeneratedFoodResult(
    val name: String,
    val brand: String = "",
    val category: FoodCategory = FoodCategory.HOME_DISH,
    val kcalPer100g: Float,
    val carbsPer100g: Float,
    val proteinPer100g: Float,
    val fatPer100g: Float,
    val fiberPer100g: Float,
    val mineralsPer100g: Float,
    val vitaminsPer100g: Float,
    val defaultUnitName: String = "份",
    val gramsPerUnit: Float = 100f,
    val aliases: String = "",
    val note: String = ""
)

data class AiGeneratedExerciseResult(
    val name: String,
    val category: ExerciseCategory = ExerciseCategory.CARDIO,
    val metValue: Float,
    val note: String = ""
)
