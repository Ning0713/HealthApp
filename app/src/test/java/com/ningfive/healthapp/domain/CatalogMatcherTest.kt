package com.ningfive.healthapp.domain

import com.ningfive.healthapp.data.local.db.SeedDataProvider
import com.ningfive.healthapp.data.local.entity.ExerciseCategory
import com.ningfive.healthapp.data.local.entity.ExerciseItemEntity
import com.ningfive.healthapp.data.local.entity.FoodCategory
import com.ningfive.healthapp.data.local.entity.FoodItemEntity
import com.ningfive.healthapp.domain.matcher.CatalogMatcher
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class CatalogMatcherTest {

    private val builtInFoods: List<FoodItemEntity> =
        SeedDataProvider.defaultFoods().mapIndexed { idx, item -> item.copy(id = (idx + 1).toLong()) }

    private val builtInExercises: List<ExerciseItemEntity> =
        SeedDataProvider.defaultExercises().mapIndexed { idx, item -> item.copy(id = (idx + 1).toLong()) }

    @Test
    fun matchFood_matchesBuiltInAliasesAndParentheticalVariants() {
        val riceMatch = CatalogMatcher.matchFood("白米饭", "", builtInFoods)
        assertNotNull(riceMatch)
        assertEquals("米饭", riceMatch!!.food.name)

        val eggMatch = CatalogMatcher.matchFood("西红柿炒鸡蛋", "", builtInFoods)
        assertNotNull(eggMatch)
        assertEquals("番茄炒蛋", eggMatch!!.food.name)

        val chickenMatch = CatalogMatcher.matchFood("水煮鸡胸肉", "", builtInFoods)
        assertNotNull(chickenMatch)
        assertEquals("鸡胸肉（熟）", chickenMatch!!.food.name)
    }

    @Test
    fun matchFood_prefersCustomLibraryOnTie() {
        val customRice = FoodItemEntity(
            id = 9999L,
            name = "米饭",
            category = FoodCategory.STAPLE.name,
            kcalPer100g = 122f,
            carbsPer100g = 27f,
            proteinPer100g = 2.8f,
            fatPer100g = 0.4f,
            isCustom = true
        )
        val combined = builtInFoods + customRice
        val match = CatalogMatcher.matchFood("米饭", "", combined)
        assertNotNull(match)
        assertTrue(match!!.food.isCustom)
        assertEquals(9999L, match.food.id)
    }

    @Test
    fun matchFood_rejectsConflictingBrandsAndReturnsNullForUncatalogedDishes() {
        val brandedCatalog = builtInFoods + FoodItemEntity(
            id = 8888L,
            name = "香辣鸡腿堡",
            brand = "麦当劳",
            category = FoodCategory.CHAIN_FAST_FOOD.name,
            kcalPer100g = 260f,
            carbsPer100g = 26f,
            proteinPer100g = 13f,
            fatPer100g = 11f,
            isCustom = false
        )

        val conflicting = CatalogMatcher.matchFood("香辣鸡腿堡", "肯德基", brandedCatalog)
        assertNull("Must not falsely match conflicting brand", conflicting)

        val unknown = CatalogMatcher.matchFood("奶奶秘制黑松露焖面", "", brandedCatalog)
        assertNull("Unrecognized dish should require user confirmation to enter custom library", unknown)
    }

    @Test
    fun matchExercise_matchesWorkoutImportNamesAndRespectsSpecificModifiers() {
        val runMatch = CatalogMatcher.matchExercise("户外跑步", builtInExercises)
        assertNotNull(runMatch)
        assertEquals("户外跑步（慢跑）", runMatch!!.exercise.name)

        val walkMatch = CatalogMatcher.matchExercise("健走", builtInExercises)
        assertNotNull(walkMatch)
        assertEquals("健走/快走", walkMatch!!.exercise.name)

        val swimMatch = CatalogMatcher.matchExercise("游泳", builtInExercises)
        assertNotNull(swimMatch)
        assertEquals("游泳（自由泳/蛙泳）", swimMatch!!.exercise.name)

        // Specific intensity modifier not in catalog should NOT blindly collapse into generic treadmill
        val inclineWalk = CatalogMatcher.matchExercise("跑步机坡度12爬坡走", builtInExercises)
        assertNull("Specific incline workout should prompt user confirmation into custom exercise library", inclineWalk)
    }

    @Test
    fun matchExercise_prefersCustomExerciseOnExactMatch() {
        val customBadminton = ExerciseItemEntity(
            id = 7777L,
            name = "羽毛球",
            category = ExerciseCategory.BALL.name,
            metValue = 6.5f,
            isCustom = true
        )
        val match = CatalogMatcher.matchExercise("羽毛球", builtInExercises + customBadminton)
        assertNotNull(match)
        assertTrue(match!!.exercise.isCustom)
        assertEquals(7777L, match.exercise.id)
    }
}
