package com.ningfive.healthapp.data.local.entity

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey
import kotlinx.serialization.Serializable

enum class ExerciseCategory(val label: String) {
    CARDIO("有氧运动"),
    STRENGTH("力量训练"),
    BALL("球类运动"),
    HOME("居家健身"),
    DAILY("日常活动");

    companion object {
        fun fromName(name: String): ExerciseCategory =
            entries.firstOrNull { it.name == name || it.label == name } ?: CARDIO
    }
}

@Serializable
@Entity(
    tableName = "exercise_items",
    indices = [Index("category"), Index("name")]
)
data class ExerciseItemEntity(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0,
    val name: String,
    val category: String,
    val metValue: Float,
    val isCustom: Boolean = false,
    val useCount: Int = 0
)
