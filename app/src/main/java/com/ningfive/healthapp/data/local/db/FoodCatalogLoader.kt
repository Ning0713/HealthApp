package com.ningfive.healthapp.data.local.db

import android.content.Context
import com.ningfive.healthapp.data.local.entity.FoodCategory
import com.ningfive.healthapp.data.local.entity.FoodItemEntity
import com.ningfive.healthapp.data.local.entity.FoodUnitOption
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

@Serializable
data class FoodCatalogJsonItem(
    val name: String,
    val category: String,
    val kcalPer100g: Float,
    val carbsPer100g: Float = 0f,
    val proteinPer100g: Float = 0f,
    val fatPer100g: Float = 0f,
    val fiberPer100g: Float = 0f,
    val mineralsPer100g: Float = 0f,
    val vitaminsPer100g: Float = 0f,
    val defaultUnitName: String = "份",
    val gramsPerUnit: Float = 100f,
    val extraUnits: List<FoodUnitOption> = emptyList(),
    val brand: String = "",
    val aliases: String = "",
    val ingredientsNote: String = ""
)

@Serializable
data class FoodCatalogDocument(
    val version: Int = 2,
    val items: List<FoodCatalogJsonItem> = emptyList()
)

object FoodCatalogLoader {

    const val ASSET_FILE_NAME = "foods_catalog_v2.json"

    private val json = Json {
        ignoreUnknownKeys = true
        isLenient = true
    }

    fun loadBuiltInCatalog(context: Context): List<FoodItemEntity> {
        val raw = runCatching {
            context.assets.open(ASSET_FILE_NAME).bufferedReader(Charsets.UTF_8).use { it.readText() }
        }.getOrNull()
        if (raw.isNullOrBlank()) {
            return SeedDataProvider.defaultFoods()
        }
        val parsed = runCatching { parseCatalogJson(raw, isCustom = false) }.getOrNull()
        return if (parsed.isNullOrEmpty()) SeedDataProvider.defaultFoods() else parsed
    }

    /**
     * Parses either a [FoodCatalogDocument] JSON object (`{"version":2,"items":[...]}`)
     * or a raw JSON array (`[{...}]`) for seamless custom food pack imports.
     */
    fun parseCatalogJson(rawJson: String, isCustom: Boolean): List<FoodItemEntity> {
        val trimmed = rawJson.trim()
        if (trimmed.isEmpty()) return emptyList()
        val items = if (trimmed.startsWith("[")) {
            json.decodeFromString<List<FoodCatalogJsonItem>>(trimmed)
        } else {
            json.decodeFromString<FoodCatalogDocument>(trimmed).items
        }
        return items
            .filter { it.name.isNotBlank() && it.kcalPer100g >= 0f }
            .map { item ->
                val cat = FoodCategory.fromName(item.category)
                FoodItemEntity(
                    name = item.name.trim(),
                    category = cat.name,
                    kcalPer100g = item.kcalPer100g.coerceAtLeast(0f),
                    carbsPer100g = item.carbsPer100g.coerceAtLeast(0f),
                    proteinPer100g = item.proteinPer100g.coerceAtLeast(0f),
                    fatPer100g = item.fatPer100g.coerceAtLeast(0f),
                    fiberPer100g = item.fiberPer100g.coerceAtLeast(0f),
                    mineralsPer100g = item.mineralsPer100g.coerceAtLeast(0f),
                    vitaminsPer100g = item.vitaminsPer100g.coerceAtLeast(0f),
                    defaultUnitName = item.defaultUnitName.trim().ifBlank { "份" },
                    gramsPerUnit = item.gramsPerUnit.coerceAtLeast(1f),
                    extraUnitsJson = FoodItemEntity.encodeUnits(item.extraUnits),
                    isCustom = isCustom,
                    brand = item.brand.trim(),
                    aliases = item.aliases.trim(),
                    ingredientsNote = item.ingredientsNote.trim()
                )
            }
    }
}
