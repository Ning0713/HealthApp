package com.ningfive.healthapp.data.local.entity

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

enum class FoodCategory(val label: String) {
    STAPLE("主食谷物"),
    MEAT_EGG("肉蛋禽鱼"),
    DAIRY_SOY("豆奶制品"),
    VEGETABLE("蔬菜菌菇"),
    FRUIT("水果"),
    HOME_DISH("家常菜肴"),
    CHAIN_FAST_FOOD("连锁快餐"),
    COFFEE_TEA("现制茶饮"),
    CONVENIENCE_TAKEOUT("便利店/外卖"),
    DRINK("瓶装饮品"),
    SNACK_NUT("零食坚果"),
    OIL_SAUCE("油脂调味");

    companion object {
        fun fromName(name: String): FoodCategory =
            entries.firstOrNull { it.name == name || it.label == name } ?: HOME_DISH
    }
}

@Serializable
data class FoodUnitOption(
    val name: String,
    val grams: Float
)

@Serializable
@Entity(
    tableName = "food_items",
    indices = [Index("category"), Index("name")]
)
data class FoodItemEntity(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0,
    val name: String,
    val category: String,
    val kcalPer100g: Float,
    val carbsPer100g: Float,
    val proteinPer100g: Float,
    val fatPer100g: Float,
    val fiberPer100g: Float = 0f,
    /** Total minerals (Na/K/Ca/Fe/Mg/P/Zn etc.) in grams per 100g */
    val mineralsPer100g: Float = 0f,
    /** Total vitamins (A/B-complex/C/D/E etc.) in grams per 100g */
    val vitaminsPer100g: Float = 0f,
    val defaultUnitName: String = "克",
    val gramsPerUnit: Float = 1f,
    val extraUnitsJson: String = "[]",
    val isCustom: Boolean = false,
    val isFavorite: Boolean = false,
    val useCount: Int = 0,
    val brand: String = "",
    val aliases: String = "",
    val ingredientsNote: String = ""
) {
    fun unitOptions(): List<FoodUnitOption> {
        val extras = runCatching {
            foodUnitJson.decodeFromString<List<FoodUnitOption>>(extraUnitsJson)
        }.getOrDefault(emptyList())
        val merged = linkedMapOf<String, FoodUnitOption>()
        merged["克"] = FoodUnitOption("克", 1f)
        if (defaultUnitName.isNotBlank() && gramsPerUnit > 0f) {
            merged[defaultUnitName] = FoodUnitOption(defaultUnitName, gramsPerUnit)
        }
        extras.filter { it.name.isNotBlank() && it.grams > 0f }.forEach {
            merged[it.name] = it
        }
        return merged.values.toList()
    }

    fun matchesQuery(rawQuery: String): Boolean {
        val tokens = rawQuery.trim().split(Regex("\\s+")).filter { it.isNotBlank() }
        if (tokens.isEmpty()) return true
        val catLabel = FoodCategory.fromName(category).label
        val haystack = "$name $brand $aliases $catLabel".lowercase()
        return tokens.all { token -> haystack.contains(token.lowercase()) }
    }

    companion object {
        private val foodUnitJson = Json { ignoreUnknownKeys = true }

        fun encodeUnits(units: List<FoodUnitOption>): String =
            foodUnitJson.encodeToString(units)
    }
}
