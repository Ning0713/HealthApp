package com.ningfive.healthapp.data.local.dao

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import com.ningfive.healthapp.data.local.entity.BodyRecordEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface BodyRecordDao {
    @Query("SELECT * FROM body_records ORDER BY date DESC, createdAt DESC")
    fun observeAllRecordsDesc(): Flow<List<BodyRecordEntity>>

    @Query("SELECT * FROM body_records ORDER BY date ASC, createdAt ASC")
    fun observeAllRecordsAsc(): Flow<List<BodyRecordEntity>>

    @Query("SELECT * FROM body_records WHERE weightKg IS NOT NULL ORDER BY date DESC, createdAt DESC LIMIT 1")
    fun observeLatestWeightRecord(): Flow<BodyRecordEntity?>

    @Query("SELECT * FROM body_records WHERE weightKg IS NOT NULL ORDER BY date DESC, createdAt DESC LIMIT 1")
    suspend fun getLatestWeightRecord(): BodyRecordEntity?

    @Query("SELECT * FROM body_records WHERE weightKg IS NOT NULL ORDER BY date ASC, createdAt ASC LIMIT 1")
    fun observeFirstWeightRecord(): Flow<BodyRecordEntity?>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertRecord(record: BodyRecordEntity): Long

    @Update
    suspend fun updateRecord(record: BodyRecordEntity)

    @Delete
    suspend fun deleteRecord(record: BodyRecordEntity)

    @Query("DELETE FROM body_records WHERE id = :id")
    suspend fun deleteRecordById(id: Long)
}
