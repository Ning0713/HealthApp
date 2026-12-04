package com.ningfive.healthapp.data.local.dao

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import com.ningfive.healthapp.data.local.entity.FoodItemEntity
import com.ningfive.healthapp.data.local.entity.FoodLogEntity
import kotlinx.coroutines.flow.Flow

data class DailyAmountTuple(
    val date: String,
    val total: Float
)

@Dao
interface FoodDao {
    @Query("SELECT * FROM food_items ORDER BY isFavorite DESC, useCount DESC, id ASC")
    fun observeAllFoods(): Flow<List<FoodItemEntity>>

    @Query("SELECT * FROM food_items ORDER BY isFavorite DESC, useCount DESC, id ASC")
    suspend fun getAllFoodsSnapshot(): List<FoodItemEntity>

    @Query("SELECT * FROM food_items WHERE isCustom = 1 ORDER BY id DESC")
    fun observeCustomFoods(): Flow<List<FoodItemEntity>>

    @Query("SELECT * FROM food_items WHERE isCustom = 0")
    suspend fun getAllBuiltInFoods(): List<FoodItemEntity>

    @Query("SELECT * FROM food_items WHERE id = :id LIMIT 1")
    suspend fun getFoodById(id: Long): FoodItemEntity?

    @Query("SELECT COUNT(*) FROM food_items")
    suspend fun countFoods(): Int

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertFood(food: FoodItemEntity): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertFoods(foods: List<FoodItemEntity>)

    @Update
    suspend fun updateFood(food: FoodItemEntity)

    @Delete
    suspend fun deleteFood(food: FoodItemEntity)

    @Query("UPDATE food_items SET useCount = useCount + 1 WHERE id = :id")
    suspend fun incrementUseCount(id: Long)

    @Query("UPDATE food_items SET isFavorite = :favorite WHERE id = :id")
    suspend fun setFavorite(id: Long, favorite: Boolean)

    // --- Food logs ---
    @Query("SELECT * FROM food_logs WHERE date = :date ORDER BY createdAt ASC")
    fun observeLogsByDate(date: String): Flow<List<FoodLogEntity>>

    @Query("SELECT * FROM food_logs WHERE date BETWEEN :startDate AND :endDate ORDER BY date ASC, createdAt ASC")
    fun observeLogsBetween(startDate: String, endDate: String): Flow<List<FoodLogEntity>>

    @Query("SELECT * FROM food_logs ORDER BY date DESC, createdAt DESC")
    fun observeAllLogs(): Flow<List<FoodLogEntity>>

    @Query("SELECT date, SUM(calories) AS total FROM food_logs WHERE date BETWEEN :startDate AND :endDate GROUP BY date")
    fun observeDailyCaloriesBetween(startDate: String, endDate: String): Flow<List<DailyAmountTuple>>

    @Query("SELECT COUNT(DISTINCT date) FROM food_logs")
    fun observeDistinctLoggedDayCount(): Flow<Int>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertLog(log: FoodLogEntity): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertLogs(logs: List<FoodLogEntity>)

    @Update
    suspend fun updateLog(log: FoodLogEntity)

    @Delete
    suspend fun deleteLog(log: FoodLogEntity)

    @Query("DELETE FROM food_logs WHERE id = :id")
    suspend fun deleteLogById(id: Long)

    @Query("SELECT * FROM food_logs")
    suspend fun getAllLogsSnapshot(): List<FoodLogEntity>

    @Query("SELECT COUNT(*) FROM food_logs WHERE foodId = :foodId")
    suspend fun countLogsByFoodId(foodId: Long): Int

    @Query("DELETE FROM food_logs WHERE foodId = :foodId")
    suspend fun deleteLogsByFoodId(foodId: Long)
}
