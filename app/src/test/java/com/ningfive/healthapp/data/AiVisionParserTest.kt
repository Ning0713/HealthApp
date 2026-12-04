package com.ningfive.healthapp.data

import com.ningfive.healthapp.data.ai.AiProviderPreset
import com.ningfive.healthapp.data.ai.AiScanMode
import com.ningfive.healthapp.data.ai.AiVisionConfig
import com.ningfive.healthapp.data.ai.AiVisionResponseParser
import com.ningfive.healthapp.data.ai.HealthGrade
import com.ningfive.healthapp.data.ai.HttpCallResult
import com.ningfive.healthapp.data.ai.OpenAiVisionClient
import com.ningfive.healthapp.data.local.entity.ExerciseCategory
import com.ningfive.healthapp.data.local.entity.FoodCategory
import com.ningfive.healthapp.data.repository.BackupSerializer
import com.ningfive.healthapp.data.repository.HealthBackupPayload
import com.ningfive.healthapp.domain.model.UserProfileSettings
import kotlinx.coroutines.test.runTest
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.int
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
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

    @Test
    fun analyzeFoodByText_autoRetriesWhenReasoningExhaustsMaxTokens() = runTest {
        val capturedPayloads = mutableListOf<String>()
        val client = OpenAiVisionClient(
            httpTransport = { _, _, body, _ ->
                capturedPayloads += body
                if (capturedPayloads.size == 1) {
                    // Attempt 1: reasoning model hits finish_reason=length with empty content
                    HttpCallResult(
                        statusCode = 200,
                        body = """
                            {
                              "choices": [
                                {
                                  "finish_reason": "length",
                                  "message": {
                                    "role": "assistant",
                                    "content": "",
                                    "reasoning_content": "让我仔细计算瑞幸生椰拿铁每100ml的碳水和脂肪..."
                                  }
                                }
                              ]
                            }
                        """.trimIndent()
                    )
                } else {
                    HttpCallResult(
                        statusCode = 200,
                        body = """
                            {
                              "choices": [
                                {
                                  "finish_reason": "stop",
                                  "message": {
                                    "role": "assistant",
                                    "content": "{\"name\":\"生椰拿铁(大杯半糖)\",\"brand\":\"瑞幸咖啡\",\"category\":\"COFFEE_TEA\",\"kcalPer100g\":62.0,\"carbsPer100g\":7.5,\"proteinPer100g\":1.4,\"fatPer100g\":2.8,\"fiberPer100g\":0.2,\"mineralsPer100g\":0.08,\"vitaminsPer100g\":0.01,\"defaultUnitName\":\"杯\",\"gramsPerUnit\":450.0,\"aliases\":\"瑞幸,生椰拿铁\",\"note\":\"按450ml半糖冰生椰拿铁估算\"}"
                                  }
                                }
                              ]
                            }
                        """.trimIndent()
                    )
                }
            },
            retryDelayMs = 0L
        )
        val config = AiVisionConfig(
            providerId = AiProviderPreset.DEEPSEEK.name,
            baseUrl = "https://api.deepseek.com",
            apiKey = "sk-test-key",
            modelName = "deepseek-flash"
        )

        val result = client.analyzeFoodByText(config, "瑞幸生椰拿铁半糖大杯")
        assertTrue("Expected retry to succeed, got ${result.exceptionOrNull()}", result.isSuccess)
        assertEquals(2, capturedPayloads.size)

        val firstJson = Json.parseToJsonElement(capturedPayloads[0]).jsonObject
        val secondJson = Json.parseToJsonElement(capturedPayloads[1]).jsonObject
        assertEquals(4096, firstJson["max_tokens"]?.jsonPrimitive?.int)
        assertEquals(8192, secondJson["max_tokens"]?.jsonPrimitive?.int)
        assertNotNull("Expected retry to include thinking disabled hint for DeepSeek", secondJson["thinking"])
        assertEquals("生椰拿铁(大杯半糖)", result.getOrThrow().name)
    }

    @Test
    fun analyzeImage_ingredients_downgradesUnsupportedThinkingParamAndRecovers() = runTest {
        val capturedPayloads = mutableListOf<String>()
        val client = OpenAiVisionClient(
            httpTransport = { _, _, body, _ ->
                capturedPayloads += body
                when (capturedPayloads.size) {
                    1 -> HttpCallResult(
                        statusCode = 200,
                        body = """{"choices":[{"finish_reason":"stop","message":{"role":"assistant","content":null}}]}"""
                    )
                    2 -> {
                        // Simulate relay rejecting `thinking` parameter on retry
                        HttpCallResult(
                            statusCode = 400,
                            body = """{"error":{"message":"Unknown field: thinking is not supported"}}"""
                        )
                    }
                    else -> HttpCallResult(
                        statusCode = 200,
                        body = """
                            {
                              "choices": [
                                {
                                  "finish_reason": "stop",
                                  "message": {
                                    "role": "assistant",
                                    "content": [
                                      {"type": "thinking", "thinking": "分析配料中"},
                                      {"type": "output_text", "text": {"value": "{\"productName\":\"无糖苏打水\",\"brand\":\"\",\"healthScore\":92,\"grade\":\"GREEN\",\"highlights\":[\"零糖零卡\"],\"riskAlerts\":[],\"mainIngredients\":[\"水\",\"碳酸氢钠\"],\"ingredientSummary\":\"配料极简干净\",\"advice\":\"减脂期可放心饮用\",\"extractedNutrition\":null}"}}
                                    ]
                                  }
                                }
                              ]
                            }
                        """.trimIndent()
                    )
                }
            },
            retryDelayMs = 0L
        )
        val config = AiVisionConfig(
            providerId = AiProviderPreset.DEEPSEEK.name,
            baseUrl = "https://api.deepseek.com",
            apiKey = "sk-test-key",
            modelName = "deepseek-flash"
        )

        val raw = client.analyzeImage(config, AiScanMode.INGREDIENTS, "data:image/jpeg;base64,AAAA")
        assertTrue("Expected compat downgrade recovery, got ${raw.exceptionOrNull()}", raw.isSuccess)
        assertEquals(3, capturedPayloads.size)
        val thirdJson = Json.parseToJsonElement(capturedPayloads[2]).jsonObject
        assertFalse("Thinking param should have been stripped after HTTP 400", thirdJson.containsKey("thinking"))

        val parsed = AiVisionResponseParser.parseIngredientsResult(raw.getOrThrow())
        assertEquals("无糖苏打水", parsed.productName)
        assertEquals(92, parsed.healthScore)
        assertEquals(HealthGrade.GREEN, parsed.grade)
    }

    @Test
    fun analyzeExerciseByText_salvagesValidJsonFromReasoningContentWhenContentStaysNull() = runTest {
        val client = OpenAiVisionClient(
            httpTransport = { _, _, _, _ ->
                HttpCallResult(
                    statusCode = 200,
                    body = """
                        {
                          "choices": [
                            {
                              "finish_reason": "stop",
                              "message": {
                                "role": "assistant",
                                "content": null,
                                "reasoning_content": "评估羽毛球双打强度，最终输出：{\"name\":\"羽毛球双打\",\"category\":\"BALL\",\"metValue\":5.8,\"note\":\"双打中等强度有氧对抗\"}"
                              }
                            }
                          ]
                        }
                    """.trimIndent()
                )
            },
            retryDelayMs = 0L
        )
        val config = AiVisionConfig(
            providerId = AiProviderPreset.CUSTOM.name,
            baseUrl = "https://relay.example.com/v1",
            apiKey = "sk-test-key",
            modelName = "custom-reasoning-model"
        )

        val result = client.analyzeExerciseByText(config, "羽毛球双打")
        assertTrue("Expected salvage from reasoning_content, got ${result.exceptionOrNull()}", result.isSuccess)
        assertEquals("羽毛球双打", result.getOrThrow().name)
        assertEquals(ExerciseCategory.BALL, result.getOrThrow().category)
        assertEquals(5.8f, result.getOrThrow().metValue, 0.05f)
    }

    @Test
    fun extractChatResponse_handlesAccidentalSseStreamAndPreservesSpaces() {
        val client = OpenAiVisionClient()
        val sseBody = """
            data: {"choices":[{"delta":{"content":"{\"name\":"}}]}
            data: {"choices":[{"delta":{"content":"\"Coca"}}]}
            data: {"choices":[{"delta":{"content":" "}}]}
            data: {"choices":[{"delta":{"content":"Cola Zero\",\"kcalPer100g\":0.0}"}}]}
            data: {"choices":[{"delta":{},"finish_reason":"stop"}]}
            data: [DONE]
        """.trimIndent()

        val extracted = client.extractChatResponse(sseBody)
        assertEquals("stop", extracted.finishReason)
        val parsed = AiVisionResponseParser.parseGeneratedFoodResult(extracted.content)
        assertEquals("Coca Cola Zero", parsed.name)
        assertEquals(0.0f, parsed.kcalPer100g, 0.01f)
    }

    @Test
    fun lowTokenCapModel_glm4vFlash_staysWithin1024Limit() {
        val client = OpenAiVisionClient()
        assertTrue(client.isLowTokenCapModel("glm-4v-flash"))
        assertEquals(1024, client.resolveInitialMaxTokens("glm-4v-flash"))
        assertEquals(1024, client.resolveRetryMaxTokens("glm-4v-flash", 1024))
        assertEquals(4096, client.resolveInitialMaxTokens("deepseek-flash"))
        assertEquals(8192, client.resolveRetryMaxTokens("deepseek-flash", 4096))
    }

    @Test
    fun extractJsonObject_handlesOrphanCloseThinkTagProseBracesAndTrailingComma() {
        val raw = """
            思考：这里提到的 {100g} 是基准单位。</think>
            好的，分析结果（注：{仅供参考}）：
            {
              "name": "烤鸡胸肉",
              "category": "MEAT_EGG",
              "kcalPer100g": 133.0,
              "carbsPer100g": 1.2,
              "proteinPer100g": 27.5,
              "fatPer100g": 2.1,
              "defaultUnitName": "块",
              "gramsPerUnit": 120.0,
            }
        """.trimIndent()

        val parsed = AiVisionResponseParser.parseGeneratedFoodResult(raw)
        assertEquals("烤鸡胸肉", parsed.name)
        assertEquals(133.0f, parsed.kcalPer100g, 0.1f)
        assertEquals(120.0f, parsed.gramsPerUnit, 0.1f)
    }

    @Test
    fun safetyFilterFinishReason_reportsActionableMessageWithoutEmptyTextError() = runTest {
        var calls = 0
        val client = OpenAiVisionClient(
            httpTransport = { _, _, _, _ ->
                calls++
                HttpCallResult(
                    statusCode = 200,
                    body = """{"choices":[{"finish_reason":"content_filter","message":{"role":"assistant","content":""}}]}"""
                )
            },
            retryDelayMs = 0L
        )
        val config = AiVisionConfig(
            baseUrl = "https://api.deepseek.com",
            apiKey = "sk-test-key",
            modelName = "deepseek-flash"
        )

        val res = client.analyzeImage(config, AiScanMode.INGREDIENTS, "data:image/jpeg;base64,AAAA")
        assertTrue(res.isFailure)
        assertEquals(1, calls)
        assertTrue(res.exceptionOrNull()!!.message!!.contains("安全过滤"))
    }

    @Test
    fun parseWorkoutResult_parsesTreadmillPhotoJsonAndInfersCalories() {
        val raw = """
            ```json
            {
              "summary": "完成 40 分钟中等强度有氧跑步机训练",
              "items": [
                {
                  "name": "室内跑步机",
                  "category": "CARDIO",
                  "durationMinutes": 40,
                  "caloriesBurned": 345.0,
                  "metValue": 7.8,
                  "note": "配速 6'15\" · 6.4km"
                }
              ]
            }
            ```
        """.trimIndent()

        val result = AiVisionResponseParser.parseWorkoutResult(raw, weightKg = 68f)
        assertEquals(1, result.items.size)
        val first = result.items[0]
        assertEquals("室内跑步机", first.name)
        assertEquals(ExerciseCategory.CARDIO, first.category)
        assertEquals(40, first.durationMinutes)
        assertEquals(345.0f, first.caloriesBurned, 0.1f)
        assertEquals(7.8f, first.metValue, 0.1f)
    }
}
