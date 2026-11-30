package com.ningfive.healthapp.domain

import com.ningfive.healthapp.data.local.db.SeedDataProvider
import com.ningfive.healthapp.domain.calculator.BmiCategory
import com.ningfive.healthapp.domain.calculator.CalorieCalculator
import com.ningfive.healthapp.domain.model.ActivityLevel
import com.ningfive.healthapp.domain.model.Gender
import com.ningfive.healthapp.domain.model.GoalMode
import com.ningfive.healthapp.domain.model.NutritionDimension
import com.ningfive.healthapp.domain.model.NutritionStatus
import com.ningfive.healthapp.domain.model.NutritionTotals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class CalorieCalculatorTest {

    @Test
    fun bmrAndTdeeMifflinStJeorMatchesExpectedFormula() {
        // Male: 10*75 + 6.25*175 - 5*25 + 5 = 750 + 1093.75 - 125 + 5 = 1723.75 -> 1724
        val maleBmr = CalorieCalculator.calculateBmr(Gender.MALE, 75f, 175f, 25)
        assertEquals(1724, maleBmr)

        // Female: 10*55 + 6.25*165 - 5*28 - 161 = 550 + 1031.25 - 140 - 161 = 1280.25 -> 1280
        val femaleBmr = CalorieCalculator.calculateBmr(Gender.FEMALE, 55f, 165f, 28)
        assertEquals(1280, femaleBmr)

        val tdee = CalorieCalculator.calculateTdee(maleBmr, ActivityLevel.LIGHT)
        assertEquals(2371, tdee)
    }

    @Test
    fun recommendedTargetsProduceValidSixDimensionRangesAndFloorProtection() {
        val targets = CalorieCalculator.calculateRecommendedTargets(
            gender = Gender.FEMALE,
            weightKg = 48f,
            heightCm = 158f,
            age = 24,
            activityLevel = ActivityLevel.SEDENTARY,
            goalMode = GoalMode.LOSE_FAT
        )
        // Safety floor >= 1200 kcal
        assertTrue(targets.dailyCalorieBudget >= 1200)
        assertTrue(targets.fatRange.minG < targets.fatRange.maxG)
        assertTrue(targets.carbsRange.minG < targets.carbsRange.maxG)
        assertTrue(targets.proteinRange.minG < targets.proteinRange.maxG)
        assertEquals(20f, targets.fiberRange.minG, 0.01f)
        assertEquals(30f, targets.fiberRange.maxG, 0.01f)
        assertEquals(4.6f, targets.mineralsRange.minG, 0.01f)
        assertEquals(6.9f, targets.mineralsRange.maxG, 0.01f)
        assertEquals(0.8f, targets.vitaminsRange.minG, 0.01f)
        assertEquals(1.2f, targets.vitaminsRange.maxG, 0.01f)
    }

    @Test
    fun chineseBmiBoundariesClassifyCorrectly() {
        assertEquals(BmiCategory.UNDERWEIGHT, CalorieCalculator.classifyBmi(18.4f))
        assertEquals(BmiCategory.NORMAL, CalorieCalculator.classifyBmi(18.5f))
        assertEquals(BmiCategory.NORMAL, CalorieCalculator.classifyBmi(23.9f))
        assertEquals(BmiCategory.OVERWEIGHT, CalorieCalculator.classifyBmi(24.0f))
        assertEquals(BmiCategory.OVERWEIGHT, CalorieCalculator.classifyBmi(27.9f))
        assertEquals(BmiCategory.OBESE, CalorieCalculator.classifyBmi(28.0f))
    }

    @Test
    fun sixDimensionBreakdownEvaluatesStatusAndMassPercentage() {
        val targets = CalorieCalculator.calculateRecommendedTargets(
            Gender.MALE, 75f, 175f, 25, ActivityLevel.LIGHT, GoalMode.LOSE_FAT
        )
        val totals = NutritionTotals(
            calories = 1500f,
            fat = 50f,         // optimal
            carbs = 120f,      // low
            protein = 180f,    // high
            fiber = 25f,       // optimal
            minerals = 5.5f,   // optimal
            vitamins = 0.5f    // low
        )
        val breakdown = CalorieCalculator.buildNutritionBreakdown(totals, targets)
        assertEquals(6, breakdown.size)

        val byDim = breakdown.associateBy { it.dimension }
        assertEquals(NutritionStatus.OPTIMAL, byDim[NutritionDimension.FAT]?.status)
        assertEquals(NutritionStatus.LOW, byDim[NutritionDimension.CARBS]?.status)
        assertEquals(NutritionStatus.HIGH, byDim[NutritionDimension.PROTEIN]?.status)
        assertEquals(NutritionStatus.OPTIMAL, byDim[NutritionDimension.FIBER]?.status)
        assertEquals(NutritionStatus.OPTIMAL, byDim[NutritionDimension.MINERALS]?.status)
        assertEquals(NutritionStatus.LOW, byDim[NutritionDimension.VITAMINS]?.status)

        val pctSum = breakdown.sumOf { it.massPercent.toDouble() }
        assertEquals(100.0, pctSum, 0.2)
    }

    @Test
    fun seedDatabaseHasRichSixDimensionFoodsAndExercises() {
        val foods = SeedDataProvider.defaultFoods()
        val exercises = SeedDataProvider.defaultExercises()
        assertTrue("Expected at least 120 foods, got ${foods.size}", foods.size >= 120)
        assertTrue("Expected at least 30 exercises, got ${exercises.size}", exercises.size >= 30)
        // Verify rice unit options contain grams and bowl
        val rice = foods.first { it.name == "米饭" }
        val units = rice.unitOptions().map { it.name }
        assertTrue(units.contains("克"))
        assertTrue(units.contains("碗"))
    }
}
