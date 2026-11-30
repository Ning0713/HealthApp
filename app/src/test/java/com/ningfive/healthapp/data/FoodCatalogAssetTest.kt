package com.ningfive.healthapp.data

import com.ningfive.healthapp.data.local.db.FoodCatalogLoader
import com.ningfive.healthapp.data.local.entity.FoodCategory
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

class FoodCatalogAssetTest {

    private fun loadAssetJson(): String {
        val candidates = listOf(
            File("src/main/assets/foods_catalog_v2.json"),
            File("app/src/main/assets/foods_catalog_v2.json")
        )
        val file = candidates.firstOrNull { it.exists() }
            ?: error("Could not locate foods_catalog_v2.json from ${File(".").absolutePath}")
        return file.readText(Charsets.UTF_8)
    }

    @Test
    fun builtInCatalogAsset_hasOver500ValidFoodsAcrossAll12Categories() {
        val rawJson = loadAssetJson()
        val foods = FoodCatalogLoader.parseCatalogJson(rawJson, isCustom = false)

        assertTrue("Expected at least 500 built-in foods, got ${foods.size}", foods.size >= 500)

        val presentCategories = foods.map { it.category }.toSet()
        for (cat in FoodCategory.entries) {
            assertTrue("Missing category ${cat.name} (${cat.label})", cat.name in presentCategories)
        }

        // Validate every entry has sane nutrition & unit numbers
        for (f in foods) {
            assertTrue("Blank name found", f.name.isNotBlank())
            assertTrue("Negative kcal for ${f.name}", f.kcalPer100g >= 0f)
            assertTrue("Negative carbs for ${f.name}", f.carbsPer100g >= 0f)
            assertTrue("Negative protein for ${f.name}", f.proteinPer100g >= 0f)
            assertTrue("Negative fat for ${f.name}", f.fatPer100g >= 0f)
            assertTrue("Invalid gramsPerUnit for ${f.name}", f.gramsPerUnit > 0f)
            assertFalse("Built-in food should not be custom: ${f.name}", f.isCustom)
        }
    }

    @Test
    fun builtInCatalogAsset_coversKeyRequestedChainsAndDailyFoods() {
        val foods = FoodCatalogLoader.parseCatalogJson(loadAssetJson(), isCustom = false)

        val requiredQueries = listOf(
            "巨无霸",
            "板烧",
            "塔斯汀",
            "萨莉亚",
            "达美乐",
            "米村",
            "康师傅",
            "鲜肉大包",
            "兰州牛肉拉面",
            "伯牙绝弦",
            "瑞幸"
        )
        for (q in requiredQueries) {
            assertTrue(
                "Expected catalog to contain match for '$q'",
                foods.any { it.matchesQuery(q) }
            )
        }

        // Multi-keyword + alias matching (brand alias + dish keyword)
        assertTrue(foods.any { it.matchesQuery("M记 巨无霸") })
        assertTrue(foods.any { it.matchesQuery("塔斯汀 汉堡") })
        assertTrue(foods.any { it.matchesQuery("达美乐 披萨") })
        assertTrue(foods.any { it.matchesQuery("米村 拌饭") })
    }

    @Test
    fun parseCatalogJson_supportsRawArrayCustomFoodPack() {
        val rawArray = """
            [
              {
                "name": "社区导入鸡胸肉丸",
                "category": "肉蛋禽鱼",
                "kcalPer100g": 148.5,
                "carbsPer100g": 4.2,
                "proteinPer100g": 24.5,
                "fatPer100g": 3.8,
                "defaultUnitName": "袋",
                "gramsPerUnit": 120,
                "brand": "健身自制",
                "aliases": "鸡肉丸,高蛋白"
              }
            ]
        """.trimIndent()
        val parsed = FoodCatalogLoader.parseCatalogJson(rawArray, isCustom = true)
        assertEquals(1, parsed.size)
        val item = parsed.first()
        assertEquals("社区导入鸡胸肉丸", item.name)
        assertEquals(FoodCategory.MEAT_EGG.name, item.category)
        assertTrue(item.isCustom)
        assertTrue(item.matchesQuery("健身自制 高蛋白"))
    }
}
