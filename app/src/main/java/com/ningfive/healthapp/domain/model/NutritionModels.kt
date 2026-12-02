package com.ningfive.healthapp.domain.model

import com.ningfive.healthapp.data.ai.AiVisionConfig
import kotlinx.serialization.Serializable
import java.time.LocalDate

enum class Gender(val label: String) {
    MALE("男"),
    FEMALE("女")
}

enum class ActivityLevel(val label: String, val multiplier: Float, val desc: String) {
    SEDENTARY("久坐办公", 1.2f, "日常较少运动"),
    LIGHT("轻度活动", 1.375f, "每周运动 1~3 次"),
    MODERATE("中度活动", 1.55f, "每周运动 3~5 次"),
    ACTIVE("高频运动", 1.725f, "每周运动 6~7 次")
}

enum class GoalMode(val label: String, val calorieDelta: Int, val desc: String) {
    LOSE_FAT("科学减脂", -400, "温和热量缺口，稳步减脂"),
    MAINTAIN("保持体重", 0, "收支平衡，维持体态"),
    GAIN_MUSCLE("健康增肌", 250, "适度盈余，配合力量训练")
}

enum class NutritionDimension(val label: String, val shortLabel: String, val unit: String = "克") {
    FAT("脂肪", "脂肪"),
    CARBS("碳水化合物", "碳水"),
    PROTEIN("蛋白质", "蛋白"),
    FIBER("膳食纤维", "纤维"),
    MINERALS("矿物质", "矿物质"),
    VITAMINS("维生素", "维生素")
}

enum class NutritionStatus(val label: String) {
    LOW("偏低"),
    OPTIMAL("达标"),
    HIGH("偏高")
}

@Serializable
data class NutritionRange(
    val minG: Float,
    val maxG: Float
) {
    val midG: Float get() = (minG + maxG) / 2f
}

@Serializable
data class NutritionTargets(
    val dailyCalorieBudget: Int = 1800,
    val fatRange: NutritionRange = NutritionRange(40f, 65f),
    val carbsRange: NutritionRange = NutritionRange(200f, 270f),
    val proteinRange: NutritionRange = NutritionRange(75f, 115f),
    val fiberRange: NutritionRange = NutritionRange(20f, 30f),
    val mineralsRange: NutritionRange = NutritionRange(4.6f, 6.9f),
    val vitaminsRange: NutritionRange = NutritionRange(0.8f, 1.2f)
) {
    fun rangeFor(dimension: NutritionDimension): NutritionRange = when (dimension) {
        NutritionDimension.FAT -> fatRange
        NutritionDimension.CARBS -> carbsRange
        NutritionDimension.PROTEIN -> proteinRange
        NutritionDimension.FIBER -> fiberRange
        NutritionDimension.MINERALS -> mineralsRange
        NutritionDimension.VITAMINS -> vitaminsRange
    }
}

data class NutritionTotals(
    val calories: Float = 0f,
    val fat: Float = 0f,
    val carbs: Float = 0f,
    val protein: Float = 0f,
    val fiber: Float = 0f,
    val minerals: Float = 0f,
    val vitamins: Float = 0f
) {
    fun valueFor(dimension: NutritionDimension): Float = when (dimension) {
        NutritionDimension.FAT -> fat
        NutritionDimension.CARBS -> carbs
        NutritionDimension.PROTEIN -> protein
        NutritionDimension.FIBER -> fiber
        NutritionDimension.MINERALS -> minerals
        NutritionDimension.VITAMINS -> vitamins
    }

    val totalNutrientGrams: Float
        get() = fat + carbs + protein + fiber + minerals + vitamins

    operator fun plus(other: NutritionTotals): NutritionTotals = NutritionTotals(
        calories = calories + other.calories,
        fat = fat + other.fat,
        carbs = carbs + other.carbs,
        protein = protein + other.protein,
        fiber = fiber + other.fiber,
        minerals = minerals + other.minerals,
        vitamins = vitamins + other.vitamins
    )
}

data class NutritionItemBreakdown(
    val dimension: NutritionDimension,
    val actualGrams: Float,
    val range: NutritionRange,
    val status: NutritionStatus,
    /** Percentage share by gram weight among the 6 dimensions (matches Mi Fitness UI) */
    val massPercent: Float
)

@Serializable
data class UserProfileSettings(
    val nickname: String = "健康记录者",
    val gender: Gender = Gender.MALE,
    val age: Int = 25,
    val heightCm: Float = 175f,
    val activityLevel: ActivityLevel = ActivityLevel.LIGHT,
    val goalMode: GoalMode = GoalMode.LOSE_FAT,
    val initialWeightKg: Float = 75f,
    val targetWeightKg: Float = 68f,
    val goalStartDate: String = LocalDate.now().toString(),
    val nutritionTargets: NutritionTargets = NutritionTargets(),
    val dailyWaterGoalMl: Int = 2000,
    val waterCupPresets: List<Int> = listOf(150, 250, 350, 500),
    val includeExerciseInBudget: Boolean = true,
    val defaultFastingPlanCode: String = "16-8",
    val customFastingHours: Int = 16,
    val fastingReminderEnabled: Boolean = true,
    val waterReminderEnabled: Boolean = false,
    val appFontScale: Float = DEFAULT_APP_FONT_SCALE,
    val aiVisionConfig: AiVisionConfig = AiVisionConfig()
) {
    companion object {
        const val MIN_APP_FONT_SCALE = 0.80f
        const val MAX_APP_FONT_SCALE = 1.30f
        const val DEFAULT_APP_FONT_SCALE = 1.00f

        fun clampFontScale(raw: Float): Float =
            raw.coerceIn(MIN_APP_FONT_SCALE, MAX_APP_FONT_SCALE)
    }
}
