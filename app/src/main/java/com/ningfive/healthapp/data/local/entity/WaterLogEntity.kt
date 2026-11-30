package com.ningfive.healthapp.data.local.entity

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey
import kotlinx.serialization.Serializable

enum class DrinkType(val label: String) {
    WATER("白开水"),
    TEA("淡茶"),
    BLACK_COFFEE("黑咖啡"),
    OTHER("其他无糖饮品");

    companion object {
        fun fromName(name: String): DrinkType =
            entries.firstOrNull { it.name == name || it.label == name } ?: WATER
    }
}

@Serializable
@Entity(
    tableName = "water_logs",
    indices = [Index("date")]
)
data class WaterLogEntity(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0,
    /** ISO local date YYYY-MM-DD */
    val date: String,
    val amountMl: Int,
    val drinkType: String = DrinkType.WATER.name,
    val createdAt: Long = System.currentTimeMillis()
)
