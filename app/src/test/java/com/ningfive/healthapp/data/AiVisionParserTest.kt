package com.ningfive.healthapp.data

import com.ningfive.healthapp.data.ai.AiProviderPreset
import com.ningfive.healthapp.data.ai.AiVisionConfig
import com.ningfive.healthapp.data.ai.AiVisionResponseParser
import com.ningfive.healthapp.data.ai.HealthGrade
import com.ningfive.healthapp.data.ai.OpenAiVisionClient
import com.ningfive.healthapp.data.local.entity.ExerciseCategory
import com.ningfive.healthapp.data.local.entity.FoodCategory
import com.ningfive.healthapp.data.repository.BackupSerializer
import com.ningfive.healthapp.data.repository.HealthBackupPayload
import com.ningfive.healthapp.domain.model.UserProfileSettings
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class AiVisionParserTest {

    @Test
    fun defaultAiConfig_prioritizesDeepSeekFlash() {
        val cfg = AiVisionConfig()
        assertEquals(AiProviderPreset.DEEPSEEK.name, cfg.providerId)
        assertEquals("https://api.deepseek.com", cfg.baseUrl)
        assertEquals("deepseek-flash", cfg.modelName)
        assertFalse(cfg.isConfigured)
    }

    @Test
    fun openAiVisionClient_buildsNormalizedChatCompletionsUrls() {
        val client = OpenAiVisionClient()
        assertEquals(
            "https://api.deepseek.com/chat/completions",
            client.buildChatCompletionsUrl("https://api.deepseek.com")
        )
        assertEquals(
            "https://api.deepseek.com/chat/completions",
            client.buildChatCompletionsUrl("https://api.deepseek.com/")
        )
        assertEquals(
            "https://dashscope.aliyuncs.com/compatible-mode/v1/chat/completions",
            client.buildChatCompletionsUrl("https://dashscope.aliyuncs.com/compatible-mode/v1")
        )
        assertEquals(
            "https://example.com/v1/chat/completions",
            client.buildChatCompletionsUrl("https://example.com/v1/chat/completions")
        )
    }

    @Test
    fun parseMealResult_handlesThinkTagAndMarkdownFence() {
        val raw = """
            <think>让我看看盘子里的食物：一份香辣鸡腿堡和一杯冰美式。</think>
            好的，这是识别结果：
            ```json
            {
              "summary": "高碳水偏高脂快餐组合，搭配无糖美式可控制额外糖分",
              "items": [
                {
                  "name": "香辣鸡腿中国汉堡",
                  "brand": "塔斯汀",
                  "category": "CHAIN_FAST_FOOD",
                  "estimatedGrams": 210,
                  "unitName": "个",
                  "amount": 1,
                  "kcalPer100g": 248.0,
                  "carbsPer100g": 27.5,
                  "proteinPer100g": 12.0,
                  "fatPer100g": 9.8,
                  "fiberPer100g": 1.2,
                  "mineralsPer100g": 0.62,
                  "vitaminsPer100g": 0.02,
                  "confidence": "高",
                  "note": "整份汉堡估算约210g"
                },
                {
                  "name": "冰美式（大杯无糖）",
                  "brand": "瑞幸咖啡",
                  "category": "COFFEE_TEA",
                  "estimatedGrams": 450,
                  "unitName": "杯",
                  "amount": 1,
                  "kcalPer100g": 3.0,
                  "carbsPer100g": 0.5,
                  "proteinPer100g": 0.2,
                  "fatPer100g": 0.0,
                  "fiberPer100g": 0.0,
                  "mineralsPer100g": 0.03,
                  "vitaminsPer100g": 0.01,
                  "confidence": "高",
                  "note": "无糖几乎零热量"
                }
              ]
            }
            ```
        """.trimIndent()

        val result = AiVisionResponseParser.parseMealResult(raw)
        assertEquals(2, result.items.size)
        assertEquals("香辣鸡腿中国汉堡", result.items[0].name)
        assertEquals("塔斯汀", result.items[0].brand)
        assertEquals(210f, result.items[0].estimatedGrams, 0.1f)
        assertEquals(520.8f, result.items[0].totalKcal, 0.2f)
        assertEquals("冰美式（大杯无糖）", result.items[1].name)
    }

    @Test
    fun parseNutritionLabelResult_convertsKjToKcalAndNormalizesPerServingToPer100g() {
        val raw = """
            {
              "productName": "原味全麦苏打饼干",
              "brand": "测试品牌",
              "category": "SNACK_NUT",
              "basisType": "per_serving",
              "servingGrams": 50.0,
              "rawEnergyValue": 1046.0,
              "rawEnergyUnit": "kJ",
              "rawCarbs": 32.0,
              "rawProtein": 4.5,
              "rawFat": 10.0,
              "rawFiber": 2.5,
              "rawSodiumMg": 300.0,
              "notes": "按每份50g标注"
            }
        """.trimIndent()

        val result = AiVisionResponseParser.parseNutritionLabelResult(raw)
        assertTrue(result.convertedFromKj)
        assertTrue(result.normalizedFromServing)
        // 1046 kJ / 4.184 = 250 kcal per 50g -> 500 kcal per 100g
        assertEquals(500.0f, result.kcalPer100g, 0.5f)
        assertEquals(64.0f, result.carbsPer100g, 0.1f)
        assertEquals(9.0f, result.proteinPer100g, 0.1f)
        assertEquals(20.0f, result.fatPer100g, 0.1f)
        assertEquals(5.0f, result.fiberPer100g, 0.1f)
        assertEquals(600.0f, result.sodiumMgPer100g, 0.5f)
        assertEquals(0.6f, result.mineralsPer100g, 0.02f)
    }

    @Test
    fun parseIngredientsResult_parsesScoreGradeRisksAndOptionalNutrition() {
        val raw = """
            {
              "productName": "某芝士夹心饼干",
              "brand": "零食工坊",
              "healthScore": 38,
              "grade": "RED",
              "highlights": ["含真实乳粉"],
              "riskAlerts": [
                {"tag": "隐形糖", "level": "high", "detail": "白砂糖与果葡糖浆位列配料前三位"},
                {"tag": "反式脂肪风险", "level": "medium", "detail": "含精炼植物油与起酥油"}
              ],
              "mainIngredients": ["小麦粉", "白砂糖", "精炼植物油", "全脂乳粉"],
              "ingredientSummary": "精制碳水与游离糖占比较高，饱腹感偏弱。",
              "advice": "减脂控糖期建议偶尝 1~2 块即可。",
              "extractedNutrition": {
                "basisType": "per_100g",
                "servingGrams": 30.0,
                "rawEnergyValue": 2092.0,
                "rawEnergyUnit": "kJ",
                "rawCarbs": 62.0,
                "rawProtein": 7.0,
                "rawFat": 24.0,
                "rawFiber": 1.2,
                "rawSodiumMg": 420.0
              }
            }
        """.trimIndent()

        val result = AiVisionResponseParser.parseIngredientsResult(raw)
        assertEquals(38, result.healthScore)
        assertEquals(HealthGrade.RED, result.grade)
        assertEquals(2, result.riskAlerts.size)
        assertEquals(4, result.mainIngredients.size)
        assertNotNull(result.extractedNutrition)
        assertEquals(500.0f, result.extractedNutrition!!.kcalPer100g, 0.5f)
    }

    @Test
    fun backupSerializer_alwaysScrubsApiKeyBeforeExport() {
        val payload = HealthBackupPayload(
            settings = UserProfileSettings(
                aiVisionConfig = AiVisionConfig(
                    providerId = AiProviderPreset.DEEPSEEK.name,
                    baseUrl = "https://api.deepseek.com",
                    apiKey = "sk-super-secret-key-12345",
                    modelName = "deepseek-flash"
                )
            )
        )
        val encoded = BackupSerializer.encode(payload)
        assertFalse("Exported backup JSON must never contain raw API key", encoded.contains("sk-super-secret-key-12345"))
        val decoded = BackupSerializer.decode(encoded)
        assertEquals("", decoded.settings.aiVisionConfig.apiKey)
        assertEquals("deepseek-flash", decoded.settings.aiVisionConfig.modelName)
    }

    @Test
    fun parseGeneratedFoodResult_parsesTextFoodJsonWithSixDimNutrientsAndUnit() {
        val raw = """
            ```json
            {
              "name": "桂馥兰香(大杯无糖)",
              "brand": "霸王茶姬",
              "category": "COFFEE_TEA",
              "kcalPer100g": 42.5,
              "carbsPer100g": 5.2,
              "proteinPer100g": 1.6,
              "fatPer100g": 1.7,
              "fiberPer100g": 0.1,
              "mineralsPer100g": 0.08,
              "vitaminsPer100g": 0.01,
              "defaultUnitName": "杯",
              "gramsPerUnit": 520.0,
              "aliases": "霸王茶姬,桂花乌龙,奶茶",
              "note": "按大杯约520ml不另加糖鲜奶茶估算"
            }
            ```
        """.trimIndent()

        val result = AiVisionResponseParser.parseGeneratedFoodResult(raw)
        assertEquals("桂馥兰香(大杯无糖)", result.name)
        assertEquals("霸王茶姬", result.brand)
        assertEquals(FoodCategory.COFFEE_TEA, result.category)
        assertEquals(42.5f, result.kcalPer100g, 0.1f)
        assertEquals("杯", result.defaultUnitName)
        assertEquals(520.0f, result.gramsPerUnit, 0.1f)
        assertTrue(result.aliases.contains("桂花乌龙"))
    }

    @Test
    fun parseGeneratedExerciseResult_parsesTextExerciseJsonAndClampsMet() {
        val raw = """
            <think>坡度12速度4.5km/h爬坡快走强度较高，MET约8.5。</think>
            {
              "name": "跑步机爬坡快走(坡度12)",
              "category": "CARDIO",
              "metValue": 8.5,
              "note": "高坡度快走心率接近慢跑，代谢当量约8.5 MET"
            }
        """.trimIndent()

        val result = AiVisionResponseParser.parseGeneratedExerciseResult(raw)
        assertEquals("跑步机爬坡快走(坡度12)", result.name)
        assertEquals(ExerciseCategory.CARDIO, result.category)
        assertEquals(8.5f, result.metValue, 0.05f)
        assertTrue(result.note.contains("8.5"))
    }
}
