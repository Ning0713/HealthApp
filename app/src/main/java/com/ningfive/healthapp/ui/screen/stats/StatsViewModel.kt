package com.ningfive.healthapp.ui.screen.stats

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.ningfive.healthapp.data.local.entity.FastingStatus
import com.ningfive.healthapp.di.AppContainer
import com.ningfive.healthapp.domain.calculator.CalorieCalculator
import com.ningfive.healthapp.domain.calculator.ExerciseAndFastingCalculator
import com.ningfive.healthapp.domain.model.NutritionItemBreakdown
import com.ningfive.healthapp.domain.model.NutritionTotals
import com.ningfive.healthapp.ui.components.DailyBarPoint
import com.ningfive.healthapp.ui.components.HeatmapDayCell
import com.ningfive.healthapp.ui.components.exerciseHeatmapColorForTier
import com.ningfive.healthapp.ui.components.heatmapColorForLevel
import com.ningfive.healthapp.ui.theme.FormatUtils
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import java.time.DayOfWeek
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.temporal.TemporalAdjusters

enum class StatsPeriod(val label: String, val days: Int) {
    DAYS_7("最近7天", 7),
    DAYS_30("最近30天", 30),
    DAYS_90("最近90天", 90)
}

data class StatsUiState(
    val period: StatsPeriod = StatsPeriod.DAYS_30,
    val totalFoodDaysAllTime: Int = 0,
    val totalExerciseDaysAllTime: Int = 0,
    val periodFoodDays: Int = 0,
    val periodExerciseDays: Int = 0,
    val calorieHeatmapCells: List<HeatmapDayCell> = emptyList(),
    val exerciseHeatmapCells: List<HeatmapDayCell> = emptyList(),
    val barChartPoints: List<DailyBarPoint> = emptyList(),
    val dailyBudget: Int = 1800,
    val avgIntakeKcal: Float = 0f,
    val avgBurnKcal: Float = 0f,
    val avgNetKcal: Float = 0f,
    val avgNutritionTotals: NutritionTotals = NutritionTotals(),
    val avgNutritionBreakdown: List<NutritionItemBreakdown> = emptyList(),
    val avgWaterMl: Int = 0,
    val waterGoalHitDays: Int = 0,
    val fastingCompletedInPeriod: Int = 0
)

class StatsViewModel(private val container: AppContainer) : ViewModel() {

    private val repo = container.healthRepository
    private val prefs = container.preferences
    private val periodFlow = MutableStateFlow(StatsPeriod.DAYS_30)

    private val rawDataFlow = combine(
        repo.observeAllFoodLogs(),
        repo.observeAllExerciseLogs(),
        repo.observeAllWaterLogs(),
        repo.observeAllFastingSessions(),
        prefs.settingsFlow
    ) { foods, exercises, waters, fasts, settings ->
        StatsRawBundle(foods, exercises, waters, fasts, settings)
    }

    val uiState: StateFlow<StatsUiState> = combine(periodFlow, rawDataFlow) { period, raw ->
        val today = LocalDate.now()
        val periodStart = today.minusDays((period.days - 1).toLong())
        val budget = raw.settings.nutritionTargets.dailyCalorieBudget
        val includeExercise = raw.settings.includeExerciseInBudget

        val foodsByDate = raw.foods.groupBy { it.date }
        val exercisesByDate = raw.exercises.groupBy { it.date }
        val waterByDate = raw.waters.groupBy { it.date }

        val totalFoodDaysAllTime = foodsByDate.keys.size
        val totalExerciseDaysAllTime = exercisesByDate.keys.size

        // Build 12-week (84-day) Mon..Sun GitHub-style calendar grid ending on this week's Sunday
        val endSunday = today.with(TemporalAdjusters.nextOrSame(DayOfWeek.SUNDAY))
        val gridStartMonday = endSunday.minusDays(83L)

        val calCells = mutableListOf<HeatmapDayCell>()
        val exCells = mutableListOf<HeatmapDayCell>()

        for (offset in 0..83) {
            val d = gridStartMonday.plusDays(offset.toLong())
            val iso = d.toString()
            val fKcal = foodsByDate[iso].orEmpty().sumOf { it.calories.toDouble() }.toFloat()
            val eKcal = exercisesByDate[iso].orEmpty().sumOf { it.caloriesBurned.toDouble() }.toFloat()
            val level = ExerciseAndFastingCalculator.evaluateCalorieHeatmap(
                foodCalories = fKcal,
                exerciseCalories = eKcal,
                dailyBudget = budget,
                includeExerciseInBudget = includeExercise
            )
            val calSummary = if (fKcal > 0f) {
                "摄入 ${FormatUtils.fmt1(fKcal)} · 运动 ${FormatUtils.fmt1(eKcal)} · 净热量 ${FormatUtils.fmt1(fKcal - eKcal)} 千卡"
            } else {
                "当日未记录饮食"
            }
            calCells += HeatmapDayCell(d, heatmapColorForLevel(level), calSummary)

            val exTier = ExerciseAndFastingCalculator.evaluateExerciseHeatmapTier(eKcal)
            val exSummary = if (eKcal > 0f) {
                "运动消耗 ${FormatUtils.fmt1(eKcal)} 千卡"
            } else {
                "当日无运动记录"
            }
            exCells += HeatmapDayCell(d, exerciseHeatmapColorForTier(exTier), exSummary)
        }

        // Period metrics
        val periodFoods = raw.foods.filter {
            val d = runCatching { LocalDate.parse(it.date) }.getOrNull()
            d != null && !d.isBefore(periodStart) && !d.isAfter(today)
        }
        val periodExercises = raw.exercises.filter {
            val d = runCatching { LocalDate.parse(it.date) }.getOrNull()
            d != null && !d.isBefore(periodStart) && !d.isAfter(today)
        }
        val periodWaters = raw.waters.filter {
            val d = runCatching { LocalDate.parse(it.date) }.getOrNull()
            d != null && !d.isBefore(periodStart) && !d.isAfter(today)
        }

        val periodFoodDays = periodFoods.map { it.date }.distinct().size
        val periodExerciseDays = periodExercises.map { it.date }.distinct().size

        val totalPeriodNutri = CalorieCalculator.aggregateFoodLogs(periodFoods)
        val foodDiv = periodFoodDays.coerceAtLeast(1).toFloat()
        val avgNutri = NutritionTotals(
            calories = totalPeriodNutri.calories / foodDiv,
            fat = totalPeriodNutri.fat / foodDiv,
            carbs = totalPeriodNutri.carbs / foodDiv,
            protein = totalPeriodNutri.protein / foodDiv,
            fiber = totalPeriodNutri.fiber / foodDiv,
            minerals = totalPeriodNutri.minerals / foodDiv,
            vitamins = totalPeriodNutri.vitamins / foodDiv
        )
        val avgBreakdown = CalorieCalculator.buildNutritionBreakdown(avgNutri, raw.settings.nutritionTargets)

        val totalPeriodBurn = periodExercises.sumOf { it.caloriesBurned.toDouble() }.toFloat()
        val avgBurn = if (periodExerciseDays > 0) totalPeriodBurn / periodExerciseDays else 0f
        val avgNet = avgNutri.calories - (totalPeriodBurn / period.days.toFloat())

        // Bar chart points (last min(period.days, 14) days for readability)
        val barDays = minOf(period.days, 14)
        val labelFmt = DateTimeFormatter.ofPattern("M/d")
        val barPoints = (0 until barDays).map { i ->
            val d = today.minusDays((barDays - 1 - i).toLong())
            val iso = d.toString()
            DailyBarPoint(
                label = d.format(labelFmt),
                intakeKcal = foodsByDate[iso].orEmpty().sumOf { it.calories.toDouble() }.toFloat(),
                burnKcal = exercisesByDate[iso].orEmpty().sumOf { it.caloriesBurned.toDouble() }.toFloat()
            )
        }

        // Water period stats
        val periodWaterByDay = periodWaters.groupBy { it.date }.mapValues { (_, list) -> list.sumOf { it.amountMl } }
        val avgWater = if (periodWaterByDay.isNotEmpty()) {
            periodWaterByDay.values.sum() / periodWaterByDay.size
        } else 0
        val waterHits = periodWaterByDay.values.count { it >= raw.settings.dailyWaterGoalMl }

        // Fasting period stats
        val zone = ZoneId.systemDefault()
        val fastingCompleted = raw.fasts.count { s ->
            s.status == FastingStatus.COMPLETED.name && run {
                val d = Instant.ofEpochMilli(s.startTimeMillis).atZone(zone).toLocalDate()
                !d.isBefore(periodStart) && !d.isAfter(today)
            }
        }

        StatsUiState(
            period = period,
            totalFoodDaysAllTime = totalFoodDaysAllTime,
            totalExerciseDaysAllTime = totalExerciseDaysAllTime,
            periodFoodDays = periodFoodDays,
            periodExerciseDays = periodExerciseDays,
            calorieHeatmapCells = calCells,
            exerciseHeatmapCells = exCells,
            barChartPoints = barPoints,
            dailyBudget = budget,
            avgIntakeKcal = avgNutri.calories,
            avgBurnKcal = avgBurn,
            avgNetKcal = avgNet,
            avgNutritionTotals = avgNutri,
            avgNutritionBreakdown = avgBreakdown,
            avgWaterMl = avgWater,
            waterGoalHitDays = waterHits,
            fastingCompletedInPeriod = fastingCompleted
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), StatsUiState())

    fun selectPeriod(period: StatsPeriod) {
        periodFlow.value = period
    }

    private data class StatsRawBundle(
        val foods: List<com.ningfive.healthapp.data.local.entity.FoodLogEntity>,
        val exercises: List<com.ningfive.healthapp.data.local.entity.ExerciseLogEntity>,
        val waters: List<com.ningfive.healthapp.data.local.entity.WaterLogEntity>,
        val fasts: List<com.ningfive.healthapp.data.local.entity.FastingSessionEntity>,
        val settings: com.ningfive.healthapp.domain.model.UserProfileSettings
    )

    companion object {
        fun factory(container: AppContainer): ViewModelProvider.Factory =
            object : ViewModelProvider.Factory {
                @Suppress("UNCHECKED_CAST")
                override fun <T : ViewModel> create(modelClass: Class<T>): T =
                    StatsViewModel(container) as T
            }
    }
}
