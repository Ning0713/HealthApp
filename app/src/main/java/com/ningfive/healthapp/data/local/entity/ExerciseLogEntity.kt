package com.ningfive.healthapp.data.local.entity

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey
import kotlinx.serialization.Serializable

object ExerciseSource {
    const val MANUAL = "MANUAL"
    const val MI_FITNESS = "com.mi.health"
    const val HEALTH_CONNECT = "HEALTH_CONNECT"
    const val FILE_IMPORT = "FILE_IMPORT"

    fun displayLabel(source: String): String = when {
        source == MANUAL -> "手动记录"
        source == MI_FITNESS -> "小米运动健康"
        source == FILE_IMPORT -> "文件导入"
        source.startsWith("com.") || source == HEALTH_CONNECT -> "Health Connect ($source)"
        else -> source
    }
}

@Serializable
@Entity(
    tableName = "exercise_logs",
    indices = [
        Index("date"),
        Index(value = ["externalRecordId"], unique = true)
    ]
)
data class ExerciseLogEntity(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0,
    /** ISO local date YYYY-MM-DD */
    val date: String,
    val exerciseId: Long? = null,
    val exerciseName: String,
    val durationMinutes: Int,
    val caloriesBurned: Float,
    val distanceMeters: Float? = null,
    val steps: Int? = null,
    val startTimeMillis: Long? = null,
    val endTimeMillis: Long? = null,
    val externalSource: String = ExerciseSource.MANUAL,
    val externalRecordId: String? = null,
    val note: String = "",
    val createdAt: Long = System.currentTimeMillis()
)
