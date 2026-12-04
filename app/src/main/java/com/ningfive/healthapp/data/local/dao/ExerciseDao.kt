package com.ningfive.healthapp.data.local.dao

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import com.ningfive.healthapp.data.local.entity.ExerciseItemEntity
import com.ningfive.healthapp.data.local.entity.ExerciseLogEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface ExerciseDao {
    @Query("SELECT * FROM exercise_items ORDER BY useCount DESC, id ASC")
    fun observeAllExercises(): Flow<List<ExerciseItemEntity>>

    @Query("SELECT * FROM exercise_items ORDER BY useCount DESC, id ASC")
    suspend fun getAllExercisesSnapshot(): List<ExerciseItemEntity>

    @Query("SELECT * FROM exercise_items WHERE id = :id LIMIT 1")
    suspend fun getExerciseById(id: Long): ExerciseItemEntity?

    @Query("SELECT * FROM exercise_items WHERE isCustom = 1 ORDER BY id DESC")
    fun observeCustomExercises(): Flow<List<ExerciseItemEntity>>

    @Query("SELECT COUNT(*) FROM exercise_items")
    suspend fun countExercises(): Int

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertExercise(item: ExerciseItemEntity): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertExercises(items: List<ExerciseItemEntity>)

    @Update
    suspend fun updateExercise(item: ExerciseItemEntity)

    @Delete
    suspend fun deleteExercise(item: ExerciseItemEntity)

    @Query("UPDATE exercise_items SET useCount = useCount + 1 WHERE id = :id")
    suspend fun incrementUseCount(id: Long)

    // --- Exercise logs ---
    @Query("SELECT * FROM exercise_logs WHERE date = :date ORDER BY createdAt ASC")
    fun observeLogsByDate(date: String): Flow<List<ExerciseLogEntity>>

    @Query("SELECT * FROM exercise_logs WHERE date BETWEEN :startDate AND :endDate ORDER BY date ASC, createdAt ASC")
    fun observeLogsBetween(startDate: String, endDate: String): Flow<List<ExerciseLogEntity>>

    @Query("SELECT * FROM exercise_logs ORDER BY date DESC, createdAt DESC")
    fun observeAllLogs(): Flow<List<ExerciseLogEntity>>

    @Query("SELECT date, SUM(caloriesBurned) AS total FROM exercise_logs WHERE date BETWEEN :startDate AND :endDate GROUP BY date")
    fun observeDailyBurnBetween(startDate: String, endDate: String): Flow<List<DailyAmountTuple>>

    @Query("SELECT COUNT(DISTINCT date) FROM exercise_logs")
    fun observeDistinctExerciseDayCount(): Flow<Int>

    @Query("SELECT * FROM exercise_logs WHERE externalRecordId = :externalRecordId LIMIT 1")
    suspend fun findByExternalRecordId(externalRecordId: String): ExerciseLogEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertLog(log: ExerciseLogEntity): Long

    @Update
    suspend fun updateLog(log: ExerciseLogEntity)

    @Delete
    suspend fun deleteLog(log: ExerciseLogEntity)

    @Query("DELETE FROM exercise_logs WHERE id = :id")
    suspend fun deleteLogById(id: Long)

    @Query("SELECT * FROM exercise_logs")
    suspend fun getAllLogsSnapshot(): List<ExerciseLogEntity>

    @Query("SELECT COUNT(*) FROM exercise_logs WHERE exerciseId = :exerciseId")
    suspend fun countLogsByExerciseId(exerciseId: Long): Int

    @Query("DELETE FROM exercise_logs WHERE exerciseId = :exerciseId")
    suspend fun deleteLogsByExerciseId(exerciseId: Long)
}
