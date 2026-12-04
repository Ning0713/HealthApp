package com.ningfive.healthapp.data.ai

import com.ningfive.healthapp.data.local.entity.ExerciseCategory
import com.ningfive.healthapp.data.local.entity.FoodCategory
import kotlinx.serialization.ExperimentalSerializationApi
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.doubleOrNull
import kotlinx.serialization.json.intOrNull
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlin.math.max
import kotlin.math.roundToInt

@OptIn(ExperimentalSerializationApi::class)
object AiVisionResponseParser {

    private val json = Json {
        ignoreUnknownKeys = true
        isLenient = true
        allowTrailingComma = true
    }

    private val pairedThinkRegex = Regex("<(?:think|thought)>[\\s\\S]*?</(?:think|thought)>", RegexOption.IGNORE_CASE)
    private val orphanCloseThinkRegex = Regex("</(?:think|thought)>", RegexOption.IGNORE_CASE)
    private val codeFenceRegex = Regex("```(json)?\\s*([\\s\\S]*?)```", RegexOption.IGNORE_CASE)

    /**
     * Strips `<think>...</think>` / `<thought>...</thought>` blocks (including orphan `</think>`
     * when proxies omit the opening tag), Markdown ```json fences, and surrounding prose,
     * returning a validated balanced `{ ... }` JSON object string.
     */
    fun extractJsonObject(rawText: String): String {
        val cleaned = stripReasoningTags(rawText)
        if (cleaned.isBlank()) {
            throw IllegalArgumentException("模型仅输出了思考过程或空内容，未返回有效 JSON，请重试。")
        }

        // 1. Prefer valid JSON objects inside Markdown code fences (preferring ```json blocks)
        val fencedBlocks = codeFenceRegex.findAll(cleaned).toList()
        val orderedFences = fencedBlocks.sortedByDescending { it.groupValues[1].equals("json", ignoreCase = true) }
        for (match in orderedFences) {
            val block = match.groupValues[2].trim()
            findFirstValidJsonObject(block)?.let { return it }
        }

        // 2. Scan all balanced `{ ... }` candidates in cleaned text and pick the first valid JsonObject
        findFirstValidJsonObject(cleaned)?.let { return it }

        // 3. Distinguish missing JSON vs truncated JSON for clearer error diagnostics
        val start = cleaned.indexOf('{')
        if (start < 0) {
            throw IllegalArgumentException("模型未返回有效 JSON 内容，请重试或切换支持结构化输出的模型。")
        }
        throw IllegalArgumentException("AI 返回的 JSON 结构不完整（可能因输出长度截断），请重试。")
    }

    /**
     * Returns a validated balanced JSON object string if present, or null when the text is blank,
     * thinking-only, plain prose, or truncated mid-JSON.
     */
    fun tryExtractValidJsonObject(rawText: String): String? =
        runCatching { extractJsonObject(rawText) }.getOrNull()

    /**
     * Checks whether [rawText] contains a valid parseable JSON object (or JSON array when
     * [allowTopLevelArray] is true, e.g., meal item arrays).
     */
    fun hasValidJsonPayload(rawText: String, allowTopLevelArray: Boolean = false): Boolean {
        if (tryExtractValidJsonObject(rawText) != null) return true
        if (!allowTopLevelArray) return false
        val cleaned = stripReasoningTags(rawText)
        val arrStart = cleaned.indexOf('[')
        if (arrStart < 0) return false
        val arrEnd = findBalancedEnd(cleaned, arrStart, '[', ']')
        if (arrEnd <= arrStart) return false
        val parsed = runCatching {
            json.parseToJsonElement(cleaned.substring(arrStart, arrEnd + 1))
        }.getOrNull()
        return parsed is JsonArray && parsed.isNotEmpty()
    }

    /**
     * Last-resort salvage for reasoning models/proxies that place the final JSON inside
     * `reasoning_content` while leaving `message.content` blank. Picks the last valid
     * balanced JSON object with at least [minKeys] top-level properties.
     */
    fun tryExtractLastValidJsonObject(rawText: String, minKeys: Int = 2): String? {
        if (rawText.isBlank()) return null
        val candidates = mutableListOf<String>()
        codeFenceRegex.findAll(rawText).forEach { match ->
            collectValidJsonObjects(match.groupValues[2], candidates)
        }
        collectValidJsonObjects(rawText, candidates)
        return candidates.lastOrNull { candidate ->
            val obj = runCatching { json.parseToJsonElement(candidate) as? JsonObject }.getOrNull()
            obj != null && obj.size >= minKeys
        }
    }

    private fun stripReasoningTags(rawText: String): String {
        var cleaned = rawText.replace(pairedThinkRegex, "").trim()
        val lastOrphanClose = orphanCloseThinkRegex.findAll(cleaned).lastOrNull()
        if (lastOrphanClose != null) {
            val afterTag = cleaned.substring(lastOrphanClose.range.last + 1).trim()
            if (afterTag.isNotBlank()) {
                cleaned = afterTag
            } else {
                // Only thinking content preceded </think> with nothing after it
                cleaned = ""
            }
        }
        return cleaned
    }

    private fun findFirstValidJsonObject(text: String): String? {
        var searchFrom = 0
        while (searchFrom < text.length) {
            val start = text.indexOf('{', searchFrom)
            if (start < 0) return null
            val end = findBalancedEnd(text, start, '{', '}')
            if (end > start) {
                val candidate = text.substring(start, end + 1)
                val parsed = runCatching { json.parseToJsonElement(candidate) }.getOrNull()
                if (parsed is JsonObject) {
                    return candidate
                }
            }
            searchFrom = start + 1
        }
        return null
    }

    private fun collectValidJsonObjects(text: String, out: MutableList<String>) {
        var searchFrom = 0
        while (searchFrom < text.length) {
            val start = text.indexOf('{', searchFrom)
            if (start < 0) return
            val end = findBalancedEnd(text, start, '{', '}')
            if (end > start) {
                val candidate = text.substring(start, end + 1)
                val parsed = runCatching { json.parseToJsonElement(candidate) }.getOrNull()
                if (parsed is JsonObject) {
                    out += candidate
                    searchFrom = end + 1
                    continue
                }
            }
            searchFrom = start + 1
        }
    }

    private fun findBalancedEnd(text: String, start: Int, openCh: Char, closeCh: Char): Int {
        var depth = 0
        var inString = false
        var escaped = false
        for (i in start until text.length) {
            val ch = text[i]
            if (inString) {
                if (escaped) {
                    escaped = false
                } else if (ch == '\\') {
                    escaped = true
                } else if (ch == '"') {
                    inString = false
                }
            } else {
                when (ch) {
                    '"' -> inString = true
                    openCh -> depth++
                    closeCh -> {
                        depth--
                        if (depth == 0) return i
                    }
                }
            }
        }
        return -1
    }

    fun parseMealResult(rawText: String): MealRecognitionResult {
        val root = runCatching {
            val jsonStr = extractJsonObject(rawText)
            json.parseToJsonElement(jsonStr).jsonObject
        }.getOrElse { firstErr ->
            // Defensive fallback if model returned a bare JSON array of meal items `[ {...}, ... ]`
            val cleaned = stripReasoningTags(rawText)
            val arrStart = cleaned.indexOf('[')
            val arrEnd = if (arrStart >= 0) findBalancedEnd(cleaned, arrStart, '[', ']') else -1
            if (arrStart >= 0 && arrEnd > arrStart) {
                val arrEl = runCatching { json.parseToJsonElement(cleaned.substring(arrStart, arrEnd + 1)) }.getOrNull()
                if (arrEl is JsonArray) {
                    JsonObject(mapOf("items" to arrEl))
                } else {
                    throw firstErr
                }
            } else {
                throw firstErr
            }
        }
        val summary = root.str("summary").ifBlank { "已完成餐食热量与营养识别" }
        val itemsArray = root["items"] as? JsonArray ?: JsonArray(emptyList())

        val items = itemsArray.mapIndexedNotNull { idx, element ->
            val obj = element as? JsonObject ?: return@mapIndexedNotNull null
            val name = obj.str("name").trim()
            if (name.isBlank()) return@mapIndexedNotNull null

            val grams = (obj.num("estimatedGrams") ?: obj.num("grams") ?: 100f).coerceIn(1f, 5000f)
            val carbs = (obj.num("carbsPer100g") ?: 0f).coerceAtLeast(0f)
            val protein = (obj.num("proteinPer100g") ?: 0f).coerceAtLeast(0f)
            val fat = (obj.num("fatPer100g") ?: 0f).coerceAtLeast(0f)
            val rawKcal = obj.num("kcalPer100g") ?: (carbs * 4f + protein * 4f + fat * 9f)
            val fiber = (obj.num("fiberPer100g") ?: 0f).coerceAtLeast(0f)
            val minerals = (obj.num("mineralsPer100g") ?: 0.3f).coerceIn(0f, 30f)
            val vitamins = (obj.num("vitaminsPer100g") ?: 0.03f).coerceIn(0f, 5f)

            RecognizedMealItem(
                id = "meal_${idx}_${name.hashCode()}",
                name = name.take(50),
                brand = obj.str("brand").trim().take(30),
                category = parseCategory(obj.str("category"), FoodCategory.HOME_DISH),
                estimatedGrams = round1(grams),
                unitName = obj.str("unitName").ifBlank { "份" }.take(10),
                amount = (obj.num("amount") ?: 1f).coerceIn(0.1f, 50f),
                kcalPer100g = round1(rawKcal.coerceAtLeast(0f)),
                carbsPer100g = round1(carbs),
                proteinPer100g = round1(protein),
                fatPer100g = round1(fat),
                fiberPer100g = round1(fiber),
                mineralsPer100g = round2(minerals),
                vitaminsPer100g = round2(vitamins),
                confidence = obj.str("confidence").ifBlank { "中" },
                note = obj.str("note").trim().take(80),
                selected = true,
                defaultUnitName = obj.str("unitName").ifBlank { "份" }.take(10),
                gramsPerUnit = round1(
                    (grams / (obj.num("amount") ?: 1f).coerceIn(0.1f, 50f)).coerceIn(1f, 3000f)
                )
            )
        }

        if (items.isEmpty()) {
            throw IllegalArgumentException("未在图片中识别到明确食物，请拉近镜头或补充文字描述后重试。")
        }

        return MealRecognitionResult(
            summary = summary,
            items = items,
            rawReply = rawText
        )
    }

    fun parseNutritionLabelResult(rawText: String): NutritionLabelResult {
        val jsonStr = extractJsonObject(rawText)
        val root = json.parseToJsonElement(jsonStr).jsonObject
        return parseNutritionLabelObject(root, rawText)
    }

    private fun parseNutritionLabelObject(root: JsonObject, rawReply: String): NutritionLabelResult {
        val productName = root.str("productName").ifBlank { "包装食品" }.trim().take(50)
        val brand = root.str("brand").trim().take(30)
        val category = parseCategory(root.str("category"), FoodCategory.SNACK_NUT)

        val basisTypeRaw = root.str("basisType").ifBlank { "per_100g" }.lowercase()
        val isPerServing = basisTypeRaw.contains("serving") || basisTypeRaw.contains("份")
        val servingGrams = (root.num("servingGrams") ?: 100f).coerceIn(1f, 5000f)
        val normalizedFromServing = isPerServing && servingGrams != 100f
        val scaleTo100g = if (normalizedFromServing) 100f / servingGrams else 1f

        val rawEnergyUnit = root.str("rawEnergyUnit").ifBlank { "kJ" }.trim()
        val isKj = rawEnergyUnit.contains("kj", ignoreCase = true) || rawEnergyUnit.contains("千焦")
        val rawEnergyValue = (root.num("rawEnergyValue") ?: 0f).coerceAtLeast(0f)

        val rawCarbs = root.num("rawCarbs")
        val rawProtein = root.num("rawProtein")
        val rawFat = root.num("rawFat")
        val rawFiber = root.num("rawFiber")
        val rawSodiumMg = root.num("rawSodiumMg")

        val convertedFromKj: Boolean
        val kcalPer100g: Float = if (rawEnergyValue > 0f) {
            convertedFromKj = isKj
            val kcalInBasis = if (isKj) rawEnergyValue / 4.184f else rawEnergyValue
            kcalInBasis * scaleTo100g
        } else {
            val fallbackKcal = root.num("kcalPer100g") ?: 0f
            convertedFromKj = isKj && fallbackKcal > 900f
            if (convertedFromKj) fallbackKcal / 4.184f else fallbackKcal
        }

        val carbsPer100g = ((rawCarbs?.times(scaleTo100g)) ?: root.num("carbsPer100g") ?: 0f).coerceAtLeast(0f)
        val proteinPer100g = ((rawProtein?.times(scaleTo100g)) ?: root.num("proteinPer100g") ?: 0f).coerceAtLeast(0f)
        val fatPer100g = ((rawFat?.times(scaleTo100g)) ?: root.num("fatPer100g") ?: 0f).coerceAtLeast(0f)
        val fiberPer100g = ((rawFiber?.times(scaleTo100g)) ?: root.num("fiberPer100g") ?: 0f).coerceAtLeast(0f)
        val sodiumMgPer100g = ((rawSodiumMg?.times(scaleTo100g)) ?: root.num("sodiumMgPer100g") ?: 0f).coerceAtLeast(0f)

        val mineralsFromSodium = sodiumMgPer100g / 1000f
        val mineralsPer100g = max(root.num("mineralsPer100g") ?: 0f, mineralsFromSodium).coerceIn(0f, 30f)
        val vitaminsPer100g = (root.num("vitaminsPer100g") ?: 0.01f).coerceIn(0f, 5f)

        val computedKcal = if (kcalPer100g > 0f) kcalPer100g else (carbsPer100g * 4f + proteinPer100g * 4f + fatPer100g * 9f)

        return NutritionLabelResult(
            productName = productName,
            brand = brand,
            category = category,
            basisType = when {
                isPerServing -> "per_serving"
                basisTypeRaw.contains("ml") -> "per_100ml"
                else -> "per_100g"
            },
            servingGrams = round1(servingGrams),
            rawEnergyValue = round1(rawEnergyValue),
            rawEnergyUnit = if (isKj) "kJ" else "kcal",
            kcalPer100g = round1(computedKcal.coerceAtLeast(0f)),
            carbsPer100g = round1(carbsPer100g),
            proteinPer100g = round1(proteinPer100g),
            fatPer100g = round1(fatPer100g),
            fiberPer100g = round1(fiberPer100g),
            sodiumMgPer100g = round1(sodiumMgPer100g),
            mineralsPer100g = round2(mineralsPer100g),
            vitaminsPer100g = round2(vitaminsPer100g),
            convertedFromKj = convertedFromKj,
            normalizedFromServing = normalizedFromServing,
            notes = root.str("notes").trim().take(150),
            rawReply = rawReply
        )
    }

    fun parseIngredientsResult(rawText: String): IngredientsAnalysisResult {
        val jsonStr = extractJsonObject(rawText)
        val root = json.parseToJsonElement(jsonStr).jsonObject

        val productName = root.str("productName").ifBlank { "待分析食品" }.trim().take(50)
        val brand = root.str("brand").trim().take(30)
        val score = (root.int("healthScore") ?: 60).coerceIn(0, 100)
        val grade = HealthGrade.fromStringOrScore(root.str("grade"), score)

        val highlights = root.strList("highlights").take(8)
        val mainIngredients = root.strList("mainIngredients").take(10)

        val riskAlerts = (root["riskAlerts"] as? JsonArray)?.mapNotNull { el ->
            val obj = el as? JsonObject ?: return@mapNotNull null
            val tag = obj.str("tag").trim()
            val detail = obj.str("detail").trim()
            if (tag.isBlank() && detail.isBlank()) return@mapNotNull null
            IngredientsRiskAlert(
                tag = tag.ifBlank { "成分提醒" },
                level = obj.str("level").lowercase().takeIf { it in setOf("high", "medium", "low") } ?: "medium",
                detail = detail.ifBlank { tag }
            )
        }.orEmpty()

        val extractedNutrition = (root["extractedNutrition"] as? JsonObject)?.let { nutObj ->
            if (nutObj.isEmpty()) null
            else runCatching {
                parseNutritionLabelObject(nutObj, rawReply = "").copy(
                    productName = nutObj.str("productName").ifBlank { productName },
                    brand = nutObj.str("brand").ifBlank { brand }
                )
            }.getOrNull()
        }

        return IngredientsAnalysisResult(
            productName = productName,
            brand = brand,
            healthScore = score,
            grade = grade,
            highlights = highlights,
            riskAlerts = riskAlerts,
            mainIngredients = mainIngredients,
            ingredientSummary = root.str("ingredientSummary").ifBlank { "已完成配料表拆解分析。" },
            advice = root.str("advice").ifBlank { "建议结合每日热量与营养目标适量食用。" },
            extractedNutrition = extractedNutrition,
            rawReply = rawText
        )
    }

    private fun parseCategory(raw: String, fallback: FoodCategory): FoodCategory {
        val cleaned = raw.trim().uppercase()
        return FoodCategory.entries.firstOrNull {
            it.name == cleaned || it.label == raw.trim()
        } ?: fallback
    }

    private fun parseExerciseCategory(raw: String, fallback: ExerciseCategory): ExerciseCategory {
        val cleaned = raw.trim().uppercase()
        return ExerciseCategory.entries.firstOrNull {
            it.name == cleaned || it.label == raw.trim()
        } ?: fallback
    }

    fun parseGeneratedFoodResult(rawText: String): AiGeneratedFoodResult {
        val jsonStr = extractJsonObject(rawText)
        val root = json.parseToJsonElement(jsonStr).jsonObject

        val name = root.str("name").ifBlank { root.str("productName") }.trim().take(50)
        if (name.isBlank()) {
            throw IllegalArgumentException("AI 未返回有效食物名称，请换一种更具体的描述重试。")
        }

        val carbs = (root.num("carbsPer100g") ?: 0f).coerceAtLeast(0f)
        val protein = (root.num("proteinPer100g") ?: 0f).coerceAtLeast(0f)
        val fat = (root.num("fatPer100g") ?: 0f).coerceAtLeast(0f)
        val fiber = (root.num("fiberPer100g") ?: 0f).coerceAtLeast(0f)
        val minerals = (root.num("mineralsPer100g") ?: 0.3f).coerceIn(0f, 30f)
        val vitamins = (root.num("vitaminsPer100g") ?: 0.03f).coerceIn(0f, 5f)

        val rawKcal = root.num("kcalPer100g") ?: 0f
        val energyUnit = root.str("energyUnit").lowercase()
        val resolvedKcal = when {
            rawKcal > 0f && (energyUnit.contains("kj") || energyUnit.contains("千焦")) -> rawKcal / 4.184f
            rawKcal > 960f -> rawKcal / 4.184f // Defensive guard if model accidentally returned kJ (>900 max pure fat)
            rawKcal > 0f -> rawKcal
            else -> carbs * 4f + protein * 4f + fat * 9f
        }

        val brand = root.str("brand").trim().take(30)
        val unitName = root.str("defaultUnitName").ifBlank { root.str("unitName") }.trim().ifBlank { "份" }.take(10)
        val gramsPerUnit = (root.num("gramsPerUnit") ?: 100f).coerceIn(1f, 3000f)

        return AiGeneratedFoodResult(
            name = name,
            brand = brand,
            category = parseCategory(root.str("category"), FoodCategory.HOME_DISH),
            kcalPer100g = round1(resolvedKcal.coerceAtLeast(0f)),
            carbsPer100g = round1(carbs),
            proteinPer100g = round1(protein),
            fatPer100g = round1(fat),
            fiberPer100g = round1(fiber),
            mineralsPer100g = round2(minerals),
            vitaminsPer100g = round2(vitamins),
            defaultUnitName = unitName,
            gramsPerUnit = round1(gramsPerUnit),
            aliases = root.str("aliases").trim().take(120),
            note = root.str("note").trim().take(120)
        )
    }

    fun parseGeneratedExerciseResult(rawText: String): AiGeneratedExerciseResult {
        val jsonStr = extractJsonObject(rawText)
        val root = json.parseToJsonElement(jsonStr).jsonObject

        val name = root.str("name").trim().take(40)
        if (name.isBlank()) {
            throw IllegalArgumentException("AI 未返回有效运动名称，请补充更具体的运动描述重试。")
        }
        val met = (root.num("metValue") ?: root.num("met") ?: 5.0f).coerceIn(1.0f, 22.0f)
        return AiGeneratedExerciseResult(
            name = name,
            category = parseExerciseCategory(root.str("category"), ExerciseCategory.CARDIO),
            metValue = round1(met),
            note = root.str("note").trim().take(120)
        )
    }

    fun parseWorkoutResult(rawText: String, weightKg: Float = 65f): WorkoutRecognitionResult {
        val root = runCatching {
            val jsonStr = extractJsonObject(rawText)
            json.parseToJsonElement(jsonStr).jsonObject
        }.getOrElse { firstErr ->
            val cleaned = stripReasoningTags(rawText)
            val arrStart = cleaned.indexOf('[')
            val arrEnd = if (arrStart >= 0) findBalancedEnd(cleaned, arrStart, '[', ']') else -1
            if (arrStart >= 0 && arrEnd > arrStart) {
                val arrEl = runCatching { json.parseToJsonElement(cleaned.substring(arrStart, arrEnd + 1)) }.getOrNull()
                if (arrEl is JsonArray) JsonObject(mapOf("items" to arrEl)) else throw firstErr
            } else {
                throw firstErr
            }
        }

        val summary = root.str("summary").ifBlank { "已完成运动记录识别" }
        val itemsArray = (root["items"] as? JsonArray)
            ?: if (root.str("name").isNotBlank()) JsonArray(listOf(root)) else JsonArray(emptyList())
        val safeWeight = weightKg.coerceIn(30f, 200f)

        val items = itemsArray.mapIndexedNotNull { idx, el ->
            val obj = el as? JsonObject ?: return@mapIndexedNotNull null
            val name = obj.str("name").trim().take(40)
            if (name.isBlank()) return@mapIndexedNotNull null
            val duration = (obj.int("durationMinutes") ?: obj.int("minutes") ?: 30).coerceIn(1, 720)
            val rawKcal = obj.num("caloriesBurned") ?: obj.num("calories") ?: obj.num("kcal")
            val rawMet = obj.num("metValue") ?: obj.num("met")
            val inferredMet = when {
                rawMet != null && rawMet > 0f -> rawMet
                rawKcal != null && rawKcal > 0f -> rawKcal / (safeWeight * (duration / 60f))
                else -> 5.5f
            }.coerceIn(1.2f, 22.0f)
            val finalKcal = (rawKcal?.takeIf { it > 0f }
                ?: (inferredMet * safeWeight * (duration / 60f))).coerceAtLeast(1f)

            RecognizedWorkoutItem(
                id = "workout_${idx}_${name.hashCode()}",
                name = name,
                category = parseExerciseCategory(obj.str("category"), ExerciseCategory.CARDIO),
                durationMinutes = duration,
                caloriesBurned = round1(finalKcal),
                metValue = round1(inferredMet),
                note = obj.str("note").trim().take(80),
                selected = true
            )
        }

        if (items.isEmpty()) {
            throw IllegalArgumentException("未在图片中识别到明确的运动项目，请拍摄清晰运动记录或补充文字说明后重试。")
        }

        return WorkoutRecognitionResult(
            summary = summary,
            items = items,
            rawReply = rawText
        )
    }

    private fun JsonObject.str(key: String): String {
        val el = this[key] ?: return ""
        if (el is JsonNull) return ""
        return runCatching { el.jsonPrimitive.contentOrNull }.getOrNull().orEmpty()
    }

    private fun JsonObject.num(key: String): Float? {
        val el = this[key] ?: return null
        if (el is JsonNull) return null
        return runCatching {
            val p = el.jsonPrimitive
            p.doubleOrNull?.toFloat()
                ?: p.contentOrNull?.replace(Regex("[^0-9.\\-]"), "")?.toFloatOrNull()
        }.getOrNull()
    }

    private fun JsonObject.int(key: String): Int? {
        val el = this[key] ?: return null
        if (el is JsonNull) return null
        return runCatching {
            val p = el.jsonPrimitive
            p.intOrNull ?: p.doubleOrNull?.roundToInt() ?: p.contentOrNull?.trim()?.toFloatOrNull()?.roundToInt()
        }.getOrNull()
    }

    private fun JsonObject.strList(key: String): List<String> {
        val arr = this[key] as? JsonArray ?: return emptyList()
        return arr.mapNotNull { el ->
            runCatching { el.jsonPrimitive.contentOrNull?.trim() }.getOrNull()
        }.filter { it.isNotBlank() }
    }

    private fun round1(v: Float): Float = (v * 10f).roundToInt() / 10f
    private fun round2(v: Float): Float = (v * 100f).roundToInt() / 100f
}
