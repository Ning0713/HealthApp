package com.ningfive.healthapp.domain.matcher

import com.ningfive.healthapp.data.local.entity.ExerciseItemEntity
import com.ningfive.healthapp.data.local.entity.FoodCategory
import com.ningfive.healthapp.data.local.entity.FoodItemEntity
import kotlin.math.max
import kotlin.math.min

data class CatalogFoodMatch(
    val food: FoodItemEntity,
    val score: Int,
    val reason: String
)

data class CatalogExerciseMatch(
    val exercise: ExerciseItemEntity,
    val score: Int,
    val reason: String
)

/**
 * Priority matcher searching both built-in local catalog and user custom catalog.
 * Designed to avoid false positives (e.g. conflicting brands or unrelated dishes) while
 * reliably matching everyday name variants, aliases, and parenthetical labels.
 */
object CatalogMatcher {

    private val noiseRegex = Regex("[\\s()（）\\[\\]【】·・•\\-_—,/\\\\、:：]+")
    private val parenContentRegex = Regex("[（(][^）)]*[）)]")

    private val foodCanonicalAliases = mapOf(
        "白米饭" to "米饭",
        "大米饭" to "米饭",
        "蒸米饭" to "米饭",
        "水煮蛋" to "水煮鸡蛋",
        "煮鸡蛋" to "水煮鸡蛋",
        "白煮蛋" to "水煮鸡蛋",
        "煎蛋" to "荷包蛋",
        "煎鸡蛋" to "荷包蛋",
        "荷包蛋" to "荷包蛋",
        "水煮鸡胸肉" to "鸡胸肉",
        "清蒸鸡胸肉" to "鸡胸肉",
        "煎鸡胸肉" to "鸡胸肉",
        "西红柿炒蛋" to "番茄炒蛋",
        "西红柿炒鸡蛋" to "番茄炒蛋",
        "番茄炒鸡蛋" to "番茄炒蛋",
        "西红柿" to "番茄",
        "大虾" to "基围虾",
        "冰美式" to "冰美式咖啡",
        "无糖冰美式" to "冰美式咖啡",
        "拿铁" to "拿铁咖啡",
        "热拿铁" to "拿铁咖啡",
        "冰拿铁" to "拿铁咖啡",
        "牛奶" to "纯牛奶",
        "全脂纯牛奶" to "纯牛奶",
        "全脂牛奶" to "纯牛奶",
        "脱脂牛奶" to "脱脂纯牛奶",
        "豆浆" to "无糖豆浆",
        "老豆腐" to "北豆腐",
        "豆腐皮" to "千张",
        "全麦吐司" to "全麦吐司面包",
        "白吐司" to "白吐司面包",
        "燕麦片" to "即食燕麦片",
        "红薯" to "蒸红薯",
        "烤红薯" to "蒸红薯",
        "紫薯" to "蒸紫薯",
        "玉米" to "煮玉米",
        "西兰花" to "西兰花",
        "焯水西兰花" to "西兰花",
        "土豆" to "蒸土豆",
        "南瓜" to "蒸南瓜"
    )

    private val exerciseCanonicalAliases = mapOf(
        "跑步" to "户外跑步",
        "慢跑" to "户外跑步",
        "户外慢跑" to "户外跑步",
        "晨跑" to "户外跑步",
        "夜跑" to "户外跑步",
        "室外跑步" to "户外跑步",
        "跑步机" to "室内跑步机",
        "室内跑" to "室内跑步机",
        "室内跑步" to "室内跑步机",
        "快走" to "健走",
        "健步走" to "健走",
        "户外健走" to "健走",
        "骑行" to "户外骑行",
        "骑车" to "户外骑行",
        "室外骑行" to "户外骑行",
        "自行车" to "户外骑行",
        "登山" to "徒步登山",
        "徒步" to "徒步登山",
        "爬山" to "徒步登山",
        "游泳" to "游泳",
        "自由泳" to "游泳",
        "蛙泳" to "游泳",
        "散步" to "日常散步",
        "力量训练" to "器械力量训练",
        "撸铁" to "器械力量训练",
        "举铁" to "器械力量训练",
        "健身操" to "有氧健身操",
        "帕梅拉" to "有氧健身操",
        "hiit" to "hiit高强度间歇",
        "拉伸" to "拉伸放松",
        "家务" to "家务整理"
    )

    // Modifiers that change workout intensity/type enough to avoid auto-collapsing into a generic item
    private val exerciseSpecificModifiers = listOf(
        "坡度", "爬坡", "冲刺", "间歇", "负重", "双打", "单打", "蝶泳", "仰泳",
        "竞速", "越野", "马拉松", "高强度", "进阶", "燃脂"
    )

    fun normalize(raw: String): String =
        raw.trim().lowercase().replace(noiseRegex, "")

    fun stripParentheses(raw: String): String =
        raw.replace(parenContentRegex, "").trim()

    fun matchFood(
        queryName: String,
        queryBrand: String = "",
        foods: List<FoodItemEntity>
    ): CatalogFoodMatch? {
        val rawName = queryName.trim()
        if (rawName.isBlank() || foods.isEmpty()) return null

        val normBrand = normalize(queryBrand)
        val normName = normalize(rawName)
        val strippedName = normalize(stripParentheses(rawName))
        val nameWithoutBrand = if (normBrand.isNotBlank() && normName.startsWith(normBrand) && normName.length > normBrand.length) {
            normName.removePrefix(normBrand)
        } else {
            normName
        }
        val canonicalName = foodCanonicalAliases[strippedName]
            ?.let { normalize(it) }
            ?: foodCanonicalAliases[normName]?.let { normalize(it) }
            ?: strippedName

        var bestMatch: CatalogFoodMatch? = null

        for (food in foods) {
            val candBrand = normalize(food.brand)
            // Never auto-match two explicitly different brands (e.g. 麦当劳 vs 肯德基, 瑞幸 vs 星巴克)
            if (normBrand.isNotBlank() && candBrand.isNotBlank() &&
                !candBrand.contains(normBrand) && !normBrand.contains(candBrand)
            ) {
                continue
            }

            val candFull = normalize(food.name)
            val candStripped = normalize(stripParentheses(food.name))
            val candWithoutBrand = if (candBrand.isNotBlank() && candFull.startsWith(candBrand) && candFull.length > candBrand.length) {
                candFull.removePrefix(candBrand)
            } else {
                candFull
            }
            val candSegments = splitSegments(food.name)
            val candAliases = food.aliases.split(',', '，', '/', '、', ';', '；')
                .map { normalize(it) }
                .filter { it.isNotBlank() }

            val brandExact = normBrand.isNotBlank() && candBrand.isNotBlank() &&
                (candBrand == normBrand || candBrand.contains(normBrand) || normBrand.contains(candBrand))
            val brandMentionedInCandName = normBrand.isNotBlank() && candFull.contains(normBrand)
            val candBrandMentionedInQuery = candBrand.isNotBlank() && normName.contains(candBrand)
            // If catalog item is branded (e.g. "麦当劳·薯条") and query has NO brand and doesn't mention the brand,
            // only allow exact full-name match so generic "薯条" doesn't silently match a random brand.
            val brandMismatchGeneric = candBrand.isNotBlank() && normBrand.isBlank() && !candBrandMentionedInQuery

            var score = 0
            var reason = ""

            when {
                // 1. Exact full name match
                candFull == normName || candWithoutBrand == nameWithoutBrand -> {
                    score = if (brandExact) 100 else if (brandMismatchGeneric) 84 else 96
                    reason = if (food.isCustom) "精准命中自建食物库" else "精准命中本地食物库"
                }

                // 2. Exact match after stripping parenthetical cooking/portion notes or via canonical alias
                !brandMismatchGeneric && (
                    candStripped == strippedName ||
                        candStripped == canonicalName ||
                        candSegments.any { it == strippedName || it == canonicalName }
                    ) -> {
                    score = if (brandExact || brandMentionedInCandName) 94 else 90
                    reason = if (food.isCustom) "匹配自建食物库" else "匹配本地食物库"
                }

                // 3. Exact alias match
                !brandMismatchGeneric && candAliases.any { it == normName || it == strippedName || it == nameWithoutBrand } -> {
                    score = if (brandExact) 92 else 86
                    reason = if (food.isCustom) "按别名命中自建库" else "按别名命中本地库"
                }

                // 4. Brand matches + strong substring containment on dish name
                (brandExact || brandMentionedInCandName || candBrandMentionedInQuery) &&
                    isStrongContainment(nameWithoutBrand, candWithoutBrand, minRatio = 0.55f) -> {
                    score = 84
                    reason = if (food.isCustom) "按品牌与名称匹配自建库" else "按品牌与名称匹配本地库"
                }

                // 5. Bidirectional strong containment on unbranded everyday dishes (e.g. "清蒸鲈鱼" vs "鲈鱼（清蒸）")
                !brandMismatchGeneric && candBrand.isBlank() && normBrand.isBlank() &&
                    (
                        isStrongContainment(strippedName, candStripped, minRatio = 0.65f) ||
                            charOverlapRatio(strippedName, candStripped) >= 0.80f
                        ) -> {
                    score = 78
                    reason = if (food.isCustom) "相似匹配自建食物库" else "相似匹配本地食物库"
                }
            }

            if (score >= 76) {
                // Slight tie-breaker bonus (+1) for custom foods so user's personalized foods win ties
                val effectiveScore = score + (if (food.isCustom) 1 else 0)
                val currentBest = bestMatch
                if (currentBest == null ||
                    effectiveScore > currentBest.score ||
                    (effectiveScore == currentBest.score && food.useCount > currentBest.food.useCount)
                ) {
                    bestMatch = CatalogFoodMatch(food = food, score = effectiveScore, reason = reason)
                }
            }
        }

        return bestMatch
    }

    fun matchExercise(
        queryName: String,
        exercises: List<ExerciseItemEntity>
    ): CatalogExerciseMatch? {
        val rawName = queryName.trim()
        if (rawName.isBlank() || exercises.isEmpty()) return null

        val normName = normalize(rawName)
        val strippedName = normalize(stripParentheses(rawName))
        val canonicalName = exerciseCanonicalAliases[strippedName]
            ?.let { normalize(it) }
            ?: exerciseCanonicalAliases[normName]?.let { normalize(it) }
            ?: strippedName

        val queryHasSpecificModifier = exerciseSpecificModifiers.any { rawName.contains(it, ignoreCase = true) }

        var bestMatch: CatalogExerciseMatch? = null

        for (ex in exercises) {
            val candFull = normalize(ex.name)
            val candStripped = normalize(stripParentheses(ex.name))
            val candSegments = splitSegments(ex.name)
            val candHasMatchingModifier = !queryHasSpecificModifier ||
                exerciseSpecificModifiers.all { mod ->
                    !rawName.contains(mod, ignoreCase = true) || ex.name.contains(mod, ignoreCase = true)
                }

            var score = 0
            var reason = ""

            when {
                candFull == normName -> {
                    score = 100
                    reason = if (ex.isCustom) "精准命中自建运动库" else "精准命中本地运动库"
                }

                candHasMatchingModifier && (
                    candStripped == strippedName ||
                        candStripped == canonicalName ||
                        candSegments.any { it == normName || it == strippedName || it == canonicalName }
                    ) -> {
                    score = 92
                    reason = if (ex.isCustom) "匹配自建运动库" else "匹配本地运动库"
                }

                candHasMatchingModifier && isStrongContainment(canonicalName, candStripped, minRatio = 0.55f) -> {
                    score = 82
                    reason = if (ex.isCustom) "相似匹配自建运动库" else "相似匹配本地运动库"
                }

                candHasMatchingModifier && charOverlapRatio(strippedName, candStripped) >= 0.78f -> {
                    score = 78
                    reason = if (ex.isCustom) "相似匹配自建运动库" else "相似匹配本地运动库"
                }
            }

            if (score >= 76) {
                val effectiveScore = score + (if (ex.isCustom) 1 else 0)
                val currentBest = bestMatch
                if (currentBest == null ||
                    effectiveScore > currentBest.score ||
                    (effectiveScore == currentBest.score && ex.useCount > currentBest.exercise.useCount)
                ) {
                    bestMatch = CatalogExerciseMatch(exercise = ex, score = effectiveScore, reason = reason)
                }
            }
        }

        return bestMatch
    }

    fun searchFoodCandidates(
        query: String,
        foods: List<FoodItemEntity>,
        limit: Int = 20
    ): List<FoodItemEntity> {
        val trimmed = query.trim()
        if (trimmed.isBlank()) {
            return foods.take(limit)
        }
        val normQ = normalize(trimmed)
        return foods
            .mapNotNull { f ->
                val catLabel = FoodCategory.fromName(f.category).label
                val haystack = normalize("${f.name} ${f.brand} ${f.aliases} $catLabel")
                val score = when {
                    normalize(f.name) == normQ -> 100
                    f.matchesQuery(trimmed) -> 85
                    haystack.contains(normQ) -> 75
                    charOverlapRatio(normQ, normalize(f.name)) >= 0.5f -> 60
                    else -> 0
                }
                if (score > 0) f to (score + if (f.isCustom) 2 else 0) else null
            }
            .sortedWith(compareByDescending<Pair<FoodItemEntity, Int>> { it.second }.thenByDescending { it.first.useCount })
            .take(limit)
            .map { it.first }
    }

    fun searchExerciseCandidates(
        query: String,
        exercises: List<ExerciseItemEntity>,
        limit: Int = 20
    ): List<ExerciseItemEntity> {
        val trimmed = query.trim()
        if (trimmed.isBlank()) return exercises.take(limit)
        val normQ = normalize(trimmed)
        return exercises
            .mapNotNull { ex ->
                val normName = normalize(ex.name)
                val score = when {
                    normName == normQ -> 100
                    ex.name.contains(trimmed, ignoreCase = true) || normName.contains(normQ) -> 85
                    charOverlapRatio(normQ, normName) >= 0.5f -> 65
                    else -> 0
                }
                if (score > 0) ex to (score + if (ex.isCustom) 2 else 0) else null
            }
            .sortedWith(compareByDescending<Pair<ExerciseItemEntity, Int>> { it.second }.thenByDescending { it.first.useCount })
            .take(limit)
            .map { it.first }
    }

    private fun splitSegments(name: String): List<String> {
        val rawParts = mutableListOf<String>()
        rawParts += stripParentheses(name)
        rawParts += name.split('/', '、', '（', '）', '(', ')')
        return rawParts.map { normalize(it) }.filter { it.length >= 2 }.distinct()
    }

    private fun isStrongContainment(a: String, b: String, minRatio: Float): Boolean {
        if (a.length < 2 || b.length < 2) return false
        val contains = a.contains(b) || b.contains(a)
        if (!contains) return false
        val ratio = min(a.length, b.length).toFloat() / max(a.length, b.length).toFloat()
        return ratio >= minRatio
    }

    private fun charOverlapRatio(a: String, b: String): Float {
        if (a.length < 2 || b.length < 2) return 0f
        val setA = a.toSet()
        val setB = b.toSet()
        val common = setA.intersect(setB).size
        val union = setA.union(setB).size
        return if (union == 0) 0f else common.toFloat() / union.toFloat()
    }
}
