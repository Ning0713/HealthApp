package com.ningfive.healthapp.data.local.entity

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey
import kotlinx.serialization.Serializable

enum class BodyMetricType(val label: String, val unit: String) {
    WEIGHT("体重", "公斤"),
    BODY_FAT("体脂率", "%"),
    CHEST("胸围", "厘米"),
    WAIST("腰围", "厘米"),
    HIP("臀围", "厘米"),
    ARM("臂围", "厘米"),
    THIGH("腿围", "厘米")
}

@Serializable
@Entity(
    tableName = "body_records",
    indices = [Index("date")]
)
data class BodyRecordEntity(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0,
    /** ISO local date YYYY-MM-DD */
    val date: String,
    val weightKg: Float? = null,
    val bodyFatPercent: Float? = null,
    val chestCm: Float? = null,
    val waistCm: Float? = null,
    val hipCm: Float? = null,
    val armCm: Float? = null,
    val thighCm: Float? = null,
    val note: String = "",
    val createdAt: Long = System.currentTimeMillis()
) {
    fun valueFor(metric: BodyMetricType): Float? = when (metric) {
        BodyMetricType.WEIGHT -> weightKg
        BodyMetricType.BODY_FAT -> bodyFatPercent
        BodyMetricType.CHEST -> chestCm
        BodyMetricType.WAIST -> waistCm
        BodyMetricType.HIP -> hipCm
        BodyMetricType.ARM -> armCm
        BodyMetricType.THIGH -> thighCm
    }
}
