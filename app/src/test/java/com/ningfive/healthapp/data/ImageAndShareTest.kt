package com.ningfive.healthapp.data

import com.ningfive.healthapp.data.ai.ImagePreprocessor
import com.ningfive.healthapp.data.local.entity.FoodLogEntity
import com.ningfive.healthapp.data.local.entity.MealType
import com.ningfive.healthapp.data.share.DailySharePosterRenderer
import com.ningfive.healthapp.data.share.DailyShareSnapshot
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

class ImageAndShareTest {

    @Test
    fun computeTargetDimensions_scalesLargeCameraPhotoProportionally() {
        // Redmi K70 standard 4:3 capture 4096x3072 -> 1024x768
        val (w, h) = ImagePreprocessor.computeTargetDimensions(4096, 3072, 1024)
        assertEquals(1024, w)
        assertEquals(768, h)

        // Portrait 3072x4096 -> 960x1280 for nutrition label mode
        val (pw, ph) = ImagePreprocessor.computeTargetDimensions(3072, 4096, 1280)
        assertEquals(960, pw)
        assertEquals(1280, ph)

        // Already smaller image keeps original dimensions
        val (sw, sh) = ImagePreprocessor.computeTargetDimensions(800, 600, 1024)
        assertEquals(800, sw)
        assertEquals(600, sh)
    }

    @Test
    fun dailySharePoster_formatsDateBadgeAndGrowsHeightWithMeals() {
        val date = LocalDate.of(2026, 11, 30) // Monday
        assertEquals("2026年11月30日 · 周一", DailySharePosterRenderer.formatDateBadge(date))

        val emptySnap = DailyShareSnapshot(
            date = date,
            nickname = "测试者",
            dailyBudgetKcal = 1800,
            intakeKcal = 0f,
            burnedKcal = 0f,
            remainingKcal = 1800f,
            netKcal = 0f,
            waterTotalMl = 500,
            waterGoalMl = 2000,
            activeFastingPlan = null,
            breakdown = emptyList(),
            foodLogs = emptyList(),
            exerciseLogs = emptyList()
        )
        val populatedSnap = emptySnap.copy(
            intakeKcal = 1350f,
            foodLogs = listOf(
                FoodLogEntity(date = date.toString(), mealType = MealType.BREAKFAST.name, foodName = "鸡蛋", unitName = "个", amount = 2f, grams = 100f, calories = 144f, carbs = 1f, protein = 13f, fat = 10f),
                FoodLogEntity(date = date.toString(), mealType = MealType.LUNCH.name, foodName = "米村石锅拌饭", unitName = "份", amount = 1f, grams = 420f, calories = 620f, carbs = 82f, protein = 24f, fat = 20f),
                FoodLogEntity(date = date.toString(), mealType = MealType.DINNER.name, foodName = "鸡胸肉沙拉", unitName = "份", amount = 1f, grams = 280f, calories = 320f, carbs = 18f, protein = 35f, fat = 11f)
            )
        )
        val emptyH = DailySharePosterRenderer.computePosterHeight(emptySnap)
        val popH = DailySharePosterRenderer.computePosterHeight(populatedSnap)
        assertTrue("Empty height should be >= 1380", emptyH >= 1380)
        assertTrue("Populated poster ($popH) should be taller than empty ($emptyH)", popH > emptyH)
    }
}
