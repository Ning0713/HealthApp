package com.ningfive.healthapp.data.local.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import com.ningfive.healthapp.data.local.entity.BodyRecordEntity
import com.ningfive.healthapp.data.local.entity.ExerciseItemEntity
import com.ningfive.healthapp.data.local.entity.ExerciseLogEntity
import com.ningfive.healthapp.data.local.entity.FastingSessionEntity
import com.ningfive.healthapp.data.local.entity.FoodItemEntity
import com.ningfive.healthapp.data.local.entity.FoodLogEntity
import com.ningfive.healthapp.data.local.entity.WaterLogEntity

@Dao
interface BackupDao {
    @Query("SELECT * FROM food_items WHERE isCustom = 1")
    suspend fun getCustomFoods(): List<FoodItemEntity>

    @Query("SELECT * FROM food_logs")
    suspend fun getAllFoodLogs(): List<FoodLogEntity>

    @Query("SELECT * FROM exercise_items WHERE isCustom = 1")
    suspend fun getCustomExercises(): List<ExerciseItemEntity>

    @Query("SELECT * FROM exercise_logs")
    suspend fun getAllExerciseLogs(): List<ExerciseLogEntity>

    @Query("SELECT * FROM water_logs")
    suspend fun getAllWaterLogs(): List<WaterLogEntity>

    @Query("SELECT * FROM body_records")
    suspend fun getAllBodyRecords(): List<BodyRecordEntity>

    @Query("SELECT * FROM fasting_sessions")
    suspend fun getAllFastingSessions(): List<FastingSessionEntity>

    @Query("DELETE FROM food_items WHERE isCustom = 1")
    suspend fun clearCustomFoods()

    @Query("DELETE FROM food_logs")
    suspend fun clearFoodLogs()

    @Query("DELETE FROM exercise_items WHERE isCustom = 1")
    suspend fun clearCustomExercises()

    @Query("DELETE FROM exercise_logs")
    suspend fun clearExerciseLogs()

    @Query("DELETE FROM water_logs")
    suspend fun clearWaterLogs()

    @Query("DELETE FROM body_records")
    suspend fun clearBodyRecords()

    @Query("DELETE FROM fasting_sessions")
    suspend fun clearFastingSessions()

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertFoods(items: List<FoodItemEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertFoodLogs(items: List<FoodLogEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertExercises(items: List<ExerciseItemEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertExerciseLogs(items: List<ExerciseLogEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertWaterLogs(items: List<WaterLogEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertBodyRecords(items: List<BodyRecordEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertFastingSessions(items: List<FastingSessionEntity>)

    @Transaction
    suspend fun replaceAllUserData(
        customFoods: List<FoodItemEntity>,
        foodLogs: List<FoodLogEntity>,
        customExercises: List<ExerciseItemEntity>,
        exerciseLogs: List<ExerciseLogEntity>,
        waterLogs: List<WaterLogEntity>,
        bodyRecords: List<BodyRecordEntity>,
        fastingSessions: List<FastingSessionEntity>
    ) {
        clearCustomFoods()
        clearFoodLogs()
        clearCustomExercises()
        clearExerciseLogs()
        clearWaterLogs()
        clearBodyRecords()
        clearFastingSessions()

        if (customFoods.isNotEmpty()) insertFoods(customFoods.map { it.copy(id = 0, isCustom = true) })
        if (foodLogs.isNotEmpty()) insertFoodLogs(foodLogs.map { it.copy(id = 0) })
        if (customExercises.isNotEmpty()) insertExercises(customExercises.map { it.copy(id = 0, isCustom = true) })
        if (exerciseLogs.isNotEmpty()) insertExerciseLogs(exerciseLogs.map { it.copy(id = 0) })
        if (waterLogs.isNotEmpty()) insertWaterLogs(waterLogs.map { it.copy(id = 0) })
        if (bodyRecords.isNotEmpty()) insertBodyRecords(bodyRecords.map { it.copy(id = 0) })
        if (fastingSessions.isNotEmpty()) insertFastingSessions(fastingSessions.map { it.copy(id = 0) })
    }
}
