package com.ningfive.healthapp.domain.calculator

import kotlin.math.max
import kotlin.math.roundToInt

enum class FastingMetabolicStage(
    val title: String,
    val hourRangeLabel: String,
    val startHour: Int,
    val description: String
) {
    DIGESTION(
        title = "血糖消化期",
        hourRangeLabel = "0~4 小时",
        startHour = 0,
        description = "身体正在消化最近一餐，血糖与胰岛素上升，优先使用葡萄糖供能。"
    ),
    GLYCOGEN(
        title = "血糖平稳期",
        hourRangeLabel = "4~12 小时",
        startHour = 4,
        description = "胰岛素逐步回落，身体开始分解肝糖原维持平稳能量供应。"
    ),
    FAT_BURN(
        title = "燃脂启动期",
        hourRangeLabel = "12~16 小时",
        startHour = 12,
        description = "肝糖原消耗殆尽，脂肪氧化效率显著提升，进入高效减脂区间。"
    ),
    AUTOPHAGY(
        title = "深度燃脂 / 自噬期",
        hourRangeLabel = "16 小时以上",
        startHour = 16,
        description = "酮体水平升高，持续燃烧储存脂肪并激活细胞自噬修复机制。"
    )
}

data class FastingProgressSnapshot(
    val elapsedMillis: Long,
    val remainingMillis: Long,
    val targetMillis: Long,
    val progressFraction: Float,
    val stage: FastingMetabolicStage,
    val isGoalReached: Boolean
)

enum class CalorieHeatmapLevel {
    NONE,       // 浅灰：未记录
    OPTIMAL,    // 绿色：80% ~ 105% 预算
    SLIGHT_OFF, // 黄色：<80% 或 105% ~ 120%
    OVER        // 红色：>120% 预算
}

object ExerciseAndFastingCalculator {

    /**
     * MET formula: kcal = MET * weight(kg) * (minutes / 60) * 1.05
     */
    fun calculateExerciseCalories(
        metValue: Float,
        weightKg: Float,
        durationMinutes: Int
    ): Float {
        if (metValue <= 0f || weightKg <= 0f || durationMinutes <= 0) return 0f
        val raw = metValue * weightKg * (durationMinutes / 60f) * 1.05f
        return (raw * 10f).roundToInt() / 10f
    }

    fun evaluateFastingProgress(
        startTimeMillis: Long,
        plannedEndTimeMillis: Long,
        nowMillis: Long
    ): FastingProgressSnapshot {
        val targetMillis = max(1L, plannedEndTimeMillis - startTimeMillis)
        val elapsedMillis = max(0L, nowMillis - startTimeMillis)
        val remainingMillis = max(0L, plannedEndTimeMillis - nowMillis)
        val progress = (elapsedMillis.toFloat() / targetMillis.toFloat()).coerceIn(0f, 1f)
        val elapsedHours = elapsedMillis / 3_600_000.0
        val stage = when {
            elapsedHours < 4.0 -> FastingMetabolicStage.DIGESTION
            elapsedHours < 12.0 -> FastingMetabolicStage.GLYCOGEN
            elapsedHours < 16.0 -> FastingMetabolicStage.FAT_BURN
            else -> FastingMetabolicStage.AUTOPHAGY
        }
        return FastingProgressSnapshot(
            elapsedMillis = elapsedMillis,
            remainingMillis = remainingMillis,
            targetMillis = targetMillis,
            progressFraction = progress,
            stage = stage,
            isGoalReached = elapsedMillis >= targetMillis
        )
    }

    /**
     * Evaluates calorie adherence color for GitHub-style heatmap:
     * - NONE: no food logged
     * - OPTIMAL (Green): net intake between 80% and 105% of budget
     * - SLIGHT_OFF (Yellow): <80% or 105%..120%
     * - OVER (Red): >120%
     */
    fun evaluateCalorieHeatmap(
        foodCalories: Float,
        exerciseCalories: Float,
        dailyBudget: Int,
        includeExerciseInBudget: Boolean
    ): CalorieHeatmapLevel {
        if (foodCalories <= 0f) return CalorieHeatmapLevel.NONE
        val effectiveBudget = max(
            1f,
            dailyBudget.toFloat() + if (includeExerciseInBudget) exerciseCalories else 0f
        )
        val ratio = foodCalories / effectiveBudget
        return when {
            ratio > 1.20f -> CalorieHeatmapLevel.OVER
            ratio >= 0.80f && ratio <= 1.05f -> CalorieHeatmapLevel.OPTIMAL
            else -> CalorieHeatmapLevel.SLIGHT_OFF
        }
    }

    /**
     * Evaluates exercise intensity tier (0..4) for the blue exercise heatmap.
     */
    fun evaluateExerciseHeatmapTier(burnedCalories: Float): Int = when {
        burnedCalories <= 0f -> 0
        burnedCalories < 150f -> 1
        burnedCalories < 300f -> 2
        burnedCalories < 500f -> 3
        else -> 4
    }

    fun formatDurationHms(millis: Long): String {
        val totalSec = max(0L, millis / 1000L)
        val h = totalSec / 3600
        val m = (totalSec % 3600) / 60
        val s = totalSec % 60
        return String.format("%02d:%02d:%02d", h, m, s)
    }
}
