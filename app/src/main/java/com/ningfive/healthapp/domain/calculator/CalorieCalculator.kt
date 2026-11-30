package com.ningfive.healthapp.domain.calculator

import com.ningfive.healthapp.data.local.entity.FoodItemEntity
import com.ningfive.healthapp.data.local.entity.FoodLogEntity
import com.ningfive.healthapp.domain.model.ActivityLevel
import com.ningfive.healthapp.domain.model.Gender
import com.ningfive.healthapp.domain.model.GoalMode
import com.ningfive.healthapp.domain.model.NutritionDimension
import com.ningfive.healthapp.domain.model.NutritionItemBreakdown
import com.ningfive.healthapp.domain.model.NutritionRange
import com.ningfive.healthapp.domain.model.NutritionStatus
import com.ningfive.healthapp.domain.model.NutritionTargets
import com.ningfive.healthapp.domain.model.NutritionTotals
import kotlin.math.max
import kotlin.math.roundToInt

enum class BmiCategory(val label: String, val advice: String) {
    UNDERWEIGHT("偏瘦", "建议适当增加优质蛋白与复合碳水摄入"),
    NORMAL("正常", "体态处于健康区间，继续保持均衡作息"),
    OVERWEIGHT("超重", "建议温和制造每日 300~500 千卡热量缺口"),
    OBESE("肥胖", "建议结合低脂高纤维饮食与规律有氧运动")
}

object CalorieCalculator {

    /**
     * Mifflin-St Jeor BMR equation.
     */
    fun calculateBmr(
        gender: Gender,
        weightKg: Float,
        heightCm: Float,
        age: Int
    ): Int {
        val base = 10f * weightKg + 6.25f * heightCm - 5f * age
        val result = when (gender) {
            Gender.MALE -> base + 5f
            Gender.FEMALE -> base - 161f
        }
        return max(1000, result.roundToInt())
    }

    fun calculateTdee(bmr: Int, activityLevel: ActivityLevel): Int =
        (bmr * activityLevel.multiplier).roundToInt()

    /**
     * Calculates recommended daily calorie budget & 6-dimension nutrition reference ranges
     * aligned with Mi Fitness calorie management + Chinese Dietary Reference Intakes.
     */
    fun calculateRecommendedTargets(
        gender: Gender,
        weightKg: Float,
        heightCm: Float,
        age: Int,
        activityLevel: ActivityLevel,
        goalMode: GoalMode
    ): NutritionTargets {
        val bmr = calculateBmr(gender, weightKg, heightCm, age)
        val tdee = calculateTdee(bmr, activityLevel)
        // Safety floor: never recommend below 95% of BMR or 1200 kcal
        val minSafeBudget = max(1200, (bmr * 0.95f).roundToInt())
        val budget = max(minSafeBudget, tdee + goalMode.calorieDelta)

        // Fat: 20% ~ 30% of daily energy (9 kcal/g)
        val fatMin = ((budget * 0.20f) / 9f).round1()
        val fatMax = ((budget * 0.30f) / 9f).round1()

        // Carbs: 45% ~ 60% of daily energy (4 kcal/g)
        val carbsMin = ((budget * 0.45f) / 4f).round1()
        val carbsMax = ((budget * 0.60f) / 4f).round1()

        // Protein: 15% ~ 25% of daily energy (4 kcal/g), boosted slightly for fat-loss / muscle gain
        val proteinLowRatio = if (goalMode == GoalMode.MAINTAIN) 0.14f else 0.16f
        val proteinHighRatio = if (goalMode == GoalMode.MAINTAIN) 0.22f else 0.26f
        val proteinMin = max(48f, (budget * proteinLowRatio) / 4f).round1()
        val proteinMax = max(proteinMin + 24f, (budget * proteinHighRatio) / 4f).round1()

        // Dietary Fiber: 20 ~ 30 g/day (Chinese Dietary Guidelines recommend ~25g)
        val fiberRange = NutritionRange(20f, 30f)
        // Total Minerals (Na/K/Ca/P/Mg/Fe/Zn sum): 4.6 ~ 6.9 g/day (aligned with Mi Fitness)
        val mineralsRange = NutritionRange(4.6f, 6.9f)
        // Total Vitamins: 0.8 ~ 1.2 g/day (aligned with Mi Fitness)
        val vitaminsRange = NutritionRange(0.8f, 1.2f)

        return NutritionTargets(
            dailyCalorieBudget = budget,
            fatRange = NutritionRange(fatMin, fatMax),
            carbsRange = NutritionRange(carbsMin, carbsMax),
            proteinRange = NutritionRange(proteinMin, proteinMax),
            fiberRange = fiberRange,
            mineralsRange = mineralsRange,
            vitaminsRange = vitaminsRange
        )
    }

    fun calculateBmi(weightKg: Float, heightCm: Float): Float {
        if (weightKg <= 0f || heightCm <= 0f) return 0f
        val hMeters = heightCm / 100f
        return (weightKg / (hMeters * hMeters)).round1()
    }

    /** Chinese adult BMI classification standard (WS/T 428-2013). */
    fun classifyBmi(bmi: Float): BmiCategory = when {
        bmi < 18.5f -> BmiCategory.UNDERWEIGHT
        bmi < 24.0f -> BmiCategory.NORMAL
        bmi < 28.0f -> BmiCategory.OVERWEIGHT
        else -> BmiCategory.OBESE
    }

    fun calculateNutrientsForGrams(food: FoodItemEntity, grams: Float): NutritionTotals {
        val ratio = (grams / 100f).coerceAtLeast(0f)
        return NutritionTotals(
            calories = (food.kcalPer100g * ratio).round1(),
            fat = (food.fatPer100g * ratio).round2(),
            carbs = (food.carbsPer100g * ratio).round2(),
            protein = (food.proteinPer100g * ratio).round2(),
            fiber = (food.fiberPer100g * ratio).round2(),
            minerals = (food.mineralsPer100g * ratio).round2(),
            vitamins = (food.vitaminsPer100g * ratio).round2()
        )
    }

    fun aggregateFoodLogs(logs: List<FoodLogEntity>): NutritionTotals {
        var kcal = 0f
        var fat = 0f
        var carbs = 0f
        var protein = 0f
        var fiber = 0f
        var minerals = 0f
        var vitamins = 0f
        for (log in logs) {
            kcal += log.calories
            fat += log.fat
            carbs += log.carbs
            protein += log.protein
            fiber += log.fiber
            minerals += log.minerals
            vitamins += log.vitamins
        }
        return NutritionTotals(
            calories = kcal.round1(),
            fat = fat.round2(),
            carbs = carbs.round2(),
            protein = protein.round2(),
            fiber = fiber.round2(),
            minerals = minerals.round2(),
            vitamins = vitamins.round2()
        )
    }

    /**
     * Builds the 6-row nutrition breakdown matching Mi Fitness "饮食结构" UI:
     * Fat, Carbs, Protein, Fiber, Minerals, Vitamins with reference ranges, status, and gram share %.
     */
    fun buildNutritionBreakdown(
        totals: NutritionTotals,
        targets: NutritionTargets
    ): List<NutritionItemBreakdown> {
        val totalMass = totals.totalNutrientGrams
        return NutritionDimension.entries.map { dim ->
            val actual = totals.valueFor(dim)
            val range = targets.rangeFor(dim)
            val status = when {
                actual < range.minG -> NutritionStatus.LOW
                actual > range.maxG -> NutritionStatus.HIGH
                else -> NutritionStatus.OPTIMAL
            }
            val pct = if (totalMass > 0f) ((actual / totalMass) * 100f).round2() else 0f
            NutritionItemBreakdown(
                dimension = dim,
                actualGrams = actual,
                range = range,
                status = status,
                massPercent = pct
            )
        }
    }

    /**
     * 1..5 calorie density indicator dots (matching ShiKaKa portion sheet).
     */
    fun calorieDensityDots(kcalPer100g: Float): Int = when {
        kcalPer100g <= 50f -> 1
        kcalPer100g <= 130f -> 2
        kcalPer100g <= 230f -> 3
        kcalPer100g <= 380f -> 4
        else -> 5
    }

    private fun Float.round1(): Float = (this * 10f).roundToInt() / 10f
    private fun Float.round2(): Float = (this * 100f).roundToInt() / 100f
}
