package com.ningfive.healthapp.data.local.dao

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import com.ningfive.healthapp.data.local.entity.FastingSessionEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface FastingDao {
    @Query("SELECT * FROM fasting_sessions WHERE status = 'ACTIVE' ORDER BY startTimeMillis DESC LIMIT 1")
    fun observeActiveSession(): Flow<FastingSessionEntity?>

    @Query("SELECT * FROM fasting_sessions WHERE status = 'ACTIVE' ORDER BY startTimeMillis DESC LIMIT 1")
    suspend fun getActiveSession(): FastingSessionEntity?

    @Query("SELECT * FROM fasting_sessions ORDER BY startTimeMillis DESC")
    fun observeAllSessionsDesc(): Flow<List<FastingSessionEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertSession(session: FastingSessionEntity): Long

    @Update
    suspend fun updateSession(session: FastingSessionEntity)

    @Delete
    suspend fun deleteSession(session: FastingSessionEntity)

    @Query("DELETE FROM fasting_sessions WHERE id = :id")
    suspend fun deleteSessionById(id: Long)
}
