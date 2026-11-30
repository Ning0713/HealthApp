package com.ningfive.healthapp.domain

import com.ningfive.healthapp.domain.calculator.CalorieHeatmapLevel
import com.ningfive.healthapp.domain.calculator.ExerciseAndFastingCalculator
import com.ningfive.healthapp.domain.calculator.FastingMetabolicStage
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ExerciseAndFastingCalculatorTest {

    @Test
    fun metExerciseCalorieCalculationIsAccurate() {
        // MET 8.0 * 70kg * 0.5h * 1.05 = 294.0 kcal
        val kcal = ExerciseAndFastingCalculator.calculateExerciseCalories(8.0f, 70f, 30)
        assertEquals(294.0f, kcal, 0.1f)
    }

    @Test
    fun fastingMetabolicStagesTransitionAtExpectedHourThresholds() {
        val start = 1_700_000_000_000L
        val plannedEnd = start + 16 * 3_600_000L

        val h2 = ExerciseAndFastingCalculator.evaluateFastingProgress(start, plannedEnd, start + 2 * 3_600_000L)
        assertEquals(FastingMetabolicStage.DIGESTION, h2.stage)
        assertFalse(h2.isGoalReached)

        val h8 = ExerciseAndFastingCalculator.evaluateFastingProgress(start, plannedEnd, start + 8 * 3_600_000L)
        assertEquals(FastingMetabolicStage.GLYCOGEN, h8.stage)
        assertEquals(0.5f, h8.progressFraction, 0.001f)

        val h13 = ExerciseAndFastingCalculator.evaluateFastingProgress(start, plannedEnd, start + 13 * 3_600_000L)
        assertEquals(FastingMetabolicStage.FAT_BURN, h13.stage)
        assertFalse(h13.isGoalReached)

        val h17 = ExerciseAndFastingCalculator.evaluateFastingProgress(start, plannedEnd, start + 17 * 3_600_000L)
        assertEquals(FastingMetabolicStage.AUTOPHAGY, h17.stage)
        assertTrue(h17.isGoalReached)
        assertEquals(0L, h17.remainingMillis)
    }

    @Test
    fun calorieHeatmapFourStateThresholdsMatchSpecification() {
        assertEquals(
            CalorieHeatmapLevel.NONE,
            ExerciseAndFastingCalculator.evaluateCalorieHeatmap(0f, 0f, 1800, true)
        )
        // 1620 / 1800 = 90% -> OPTIMAL
        assertEquals(
            CalorieHeatmapLevel.OPTIMAL,
            ExerciseAndFastingCalculator.evaluateCalorieHeatmap(1620f, 0f, 1800, true)
        )
        // 1000 / 1800 = 55% (<80%) -> SLIGHT_OFF
        assertEquals(
            CalorieHeatmapLevel.SLIGHT_OFF,
            ExerciseAndFastingCalculator.evaluateCalorieHeatmap(1000f, 0f, 1800, true)
        )
        // 2000 / 1800 = 111% (105..120%) -> SLIGHT_OFF
        assertEquals(
            CalorieHeatmapLevel.SLIGHT_OFF,
            ExerciseAndFastingCalculator.evaluateCalorieHeatmap(2000f, 0f, 1800, false)
        )
        // 2300 / 1800 = 127% (>120%) -> OVER
        assertEquals(
            CalorieHeatmapLevel.OVER,
            ExerciseAndFastingCalculator.evaluateCalorieHeatmap(2300f, 0f, 1800, false)
        )
        // With 500 kcal exercise included: 2300 / 2300 = 100% -> OPTIMAL
        assertEquals(
            CalorieHeatmapLevel.OPTIMAL,
            ExerciseAndFastingCalculator.evaluateCalorieHeatmap(2300f, 500f, 1800, true)
        )
    }
}
