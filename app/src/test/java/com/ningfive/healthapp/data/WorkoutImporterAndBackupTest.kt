package com.ningfive.healthapp.data

import com.ningfive.healthapp.data.workout.WorkoutFileImporter
import com.ningfive.healthapp.data.local.entity.BodyRecordEntity
import com.ningfive.healthapp.data.local.entity.ExerciseSource
import com.ningfive.healthapp.data.local.entity.FoodLogEntity
import com.ningfive.healthapp.data.local.entity.MealType
import com.ningfive.healthapp.data.local.entity.WaterLogEntity
import com.ningfive.healthapp.data.repository.BackupSerializer
import com.ningfive.healthapp.data.repository.HealthBackupPayload
import com.ningfive.healthapp.domain.model.UserProfileSettings
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.ZoneOffset

class WorkoutImporterAndBackupTest {

    @Test
    fun tcxWorkoutFileParsesCaloriesDurationAndDistance() {
        val sampleTcx = """
            <?xml version="1.0" encoding="UTF-8"?>
            <TrainingCenterDatabase>
              <Activities>
                <Activity Sport="Walking">
                  <Id>2026-11-20T09:00:00Z</Id>
                  <Lap StartTime="2026-11-20T09:00:00Z">
                    <TotalTimeSeconds>1610.0</TotalTimeSeconds>
                    <DistanceMeters>2010.0</DistanceMeters>
                    <Calories>243</Calories>
                  </Lap>
                </Activity>
              </Activities>
            </TrainingCenterDatabase>
        """.trimIndent()

        val logs = WorkoutFileImporter.parseWorkoutFile(sampleTcx, 75f, ZoneOffset.UTC)
        assertEquals(1, logs.size)
        val w = logs.first()
        assertEquals("2026-11-20", w.date)
        assertEquals("健走", w.exerciseName)
        assertEquals(27, w.durationMinutes)
        assertEquals(243f, w.caloriesBurned, 0.1f)
        assertEquals(2010f, w.distanceMeters ?: 0f, 0.5f)
        assertEquals(ExerciseSource.FILE_IMPORT, w.externalSource)
        assertNotNull(w.externalRecordId)
    }

    @Test
    fun gpxTrackFileComputesDistanceAndCalories() {
        val sampleGpx = """
            <?xml version="1.0" encoding="UTF-8"?>
            <gpx version="1.1">
              <trk>
                <name>Morning Running</name>
                <trkseg>
                  <trkpt lat="31.2300" lon="121.4700"><time>2026-11-25T07:00:00Z</time></trkpt>
                  <trkpt lat="31.2400" lon="121.4700"><time>2026-11-25T07:20:00Z</time></trkpt>
                </trkseg>
              </trk>
            </gpx>
        """.trimIndent()

        val logs = WorkoutFileImporter.parseWorkoutFile(sampleGpx, 70f, ZoneOffset.UTC)
        assertEquals(1, logs.size)
        val w = logs.first()
        assertEquals("2026-11-25", w.date)
        assertEquals("户外跑步", w.exerciseName)
        assertEquals(20, w.durationMinutes)
        assertTrue((w.distanceMeters ?: 0f) > 1000f)
        assertTrue(w.caloriesBurned > 150f)
    }

    @Test
    fun backupJsonRoundTripPreservesSixDimensionNutrientsAndSettings() {
        val payload = HealthBackupPayload(
            settings = UserProfileSettings(nickname = "测试用户", dailyWaterGoalMl = 2400, appFontScale = 1.15f),
            foodLogs = listOf(
                FoodLogEntity(
                    date = "2026-11-28",
                    mealType = MealType.LUNCH.name,
                    foodName = "米饭",
                    unitName = "碗",
                    amount = 1.5f,
                    grams = 225f,
                    calories = 261f,
                    carbs = 58.3f,
                    protein = 5.85f,
                    fat = 0.68f,
                    fiber = 0.68f,
                    minerals = 0.27f,
                    vitamins = 0.02f
                )
            ),
            waterLogs = listOf(WaterLogEntity(date = "2026-11-28", amountMl = 300)),
            bodyRecords = listOf(BodyRecordEntity(date = "2026-11-28", weightKg = 72.5f, waistCm = 82.0f))
        )

        val encoded = BackupSerializer.encode(payload)
        val decoded = BackupSerializer.decode(encoded)

        assertEquals("测试用户", decoded.settings.nickname)
        assertEquals(2400, decoded.settings.dailyWaterGoalMl)
        assertEquals(1.15f, decoded.settings.appFontScale, 0.001f)
        assertEquals(0.80f, UserProfileSettings.clampFontScale(0.30f), 0.001f)
        assertEquals(1.30f, UserProfileSettings.clampFontScale(2.50f), 0.001f)
        assertEquals(1, decoded.foodLogs.size)
        assertEquals(0.27f, decoded.foodLogs.first().minerals, 0.001f)
        assertEquals(0.02f, decoded.foodLogs.first().vitamins, 0.001f)
        assertEquals(72.5f, decoded.bodyRecords.first().weightKg ?: 0f, 0.01f)
    }
}
