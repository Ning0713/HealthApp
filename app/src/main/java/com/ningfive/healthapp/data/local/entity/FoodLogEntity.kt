package com.ningfive.healthapp.data.local.entity

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey
import kotlinx.serialization.Serializable

enum class MealType(val label: String, val sortOrder: Int) {
    BREAKFAST("早餐", 0),
    LUNCH("午餐", 1),
    DINNER("晚餐", 2),
    SNACK("加餐", 3);

    companion object {
        fun fromName(name: String): MealType =
            entries.firstOrNull { it.name == name || it.label == name } ?: LUNCH
    }
}

@Serializable
@Entity(
    tableName = "food_logs",
    indices = [Index("date"), Index("mealType")]
)
data class FoodLogEntity(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0,
    /** ISO local date YYYY-MM-DD */
    val date: String,
    val mealType: String,
    val foodId: Long? = null,
    val foodName: String,
    val unitName: String,
    val amount: Float,
    val grams: Float,
    val calories: Float,
    val carbs: Float,
    val protein: Float,
    val fat: Float,
    val fiber: Float = 0f,
    val minerals: Float = 0f,
    val vitamins: Float = 0f,
    val createdAt: Long = System.currentTimeMillis()
)
