package com.ningfive.healthapp.ui.screen.body

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.ningfive.healthapp.data.local.entity.BodyMetricType
import com.ningfive.healthapp.data.local.entity.BodyRecordEntity
import com.ningfive.healthapp.di.AppContainer
import com.ningfive.healthapp.domain.calculator.BmiCategory
import com.ningfive.healthapp.domain.calculator.CalorieCalculator
import com.ningfive.healthapp.ui.components.TrendPoint
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.time.LocalDate
import java.time.temporal.ChronoUnit
import kotlin.math.abs

enum class BodyTimeRange(val label: String, val days: Long?) {
    MONTH("月", 30L),
    HALF_YEAR("半年", 180L),
    YEAR("年", 365L),
    ALL("所有时间", null)
}

data class MetricLatestInfo(
    val value: Float,
    val date: String,
    val deltaFromFirst: Float?
)

data class BodyUiState(
    val selectedRange: BodyTimeRange = BodyTimeRange.MONTH,
    val selectedMetric: BodyMetricType = BodyMetricType.WEIGHT,
    val allRecordsDesc: List<BodyRecordEntity> = emptyList(),
    val trendPoints: List<TrendPoint> = emptyList(),
    val latestWeightKg: Float? = null,
    val latestWeightDate: String? = null,
    val heightCm: Float = 175f,
    val bmi: Float = 0f,
    val bmiCategory: BmiCategory? = null,
    val initialWeightKg: Float = 75f,
    val targetWeightKg: Float = 68f,
    val goalStartDate: String = LocalDate.now().toString(),
    val daysSinceGoalStart: Long = 0L,
    val weightChangeFromInitial: Float = 0f,
    val goalProgressFraction: Float = 0f,
    val latestByMetric: Map<BodyMetricType, MetricLatestInfo> = emptyMap()
)

class BodyViewModel(private val container: AppContainer) : ViewModel() {

    private val repo = container.healthRepository
    private val prefs = container.preferences

    private val rangeFlow = MutableStateFlow(BodyTimeRange.MONTH)
    private val metricFlow = MutableStateFlow(BodyMetricType.WEIGHT)

    val uiState: StateFlow<BodyUiState> = combine(
        rangeFlow,
        metricFlow,
        repo.observeBodyRecordsAsc(),
        prefs.settingsFlow
    ) { range, metric, ascRecords, settings ->
        val cutoff = range.days?.let { LocalDate.now().minusDays(it) }
        val filteredPoints = ascRecords.mapNotNull { rec ->
            val v = rec.valueFor(metric) ?: return@mapNotNull null
            val d = runCatching { LocalDate.parse(rec.date) }.getOrNull() ?: return@mapNotNull null
            if (cutoff != null && d.isBefore(cutoff)) return@mapNotNull null
            TrendPoint(d, v)
        }

        val latestMap = buildMap {
            BodyMetricType.entries.forEach { m ->
                val list = ascRecords.mapNotNull { r -> r.valueFor(m)?.let { it to r.date } }
                if (list.isNotEmpty()) {
                    val first = list.first().first
                    val last = list.last()
                    val delta = if (list.size >= 2) last.first - first else null
                    put(m, MetricLatestInfo(last.first, last.second, delta))
                }
            }
        }

        val latestWeightInfo = latestMap[BodyMetricType.WEIGHT]
        val currentW = latestWeightInfo?.value ?: settings.initialWeightKg
        val bmi = CalorieCalculator.calculateBmi(currentW, settings.heightCm)
        val bmiCat = if (bmi > 0f) CalorieCalculator.classifyBmi(bmi) else null

        val totalGoalSpan = abs(settings.initialWeightKg - settings.targetWeightKg)
        val progressed = if (settings.initialWeightKg >= settings.targetWeightKg) {
            settings.initialWeightKg - currentW
        } else {
            currentW - settings.initialWeightKg
        }
        val progressFraction = if (totalGoalSpan > 0.1f) {
            (progressed / totalGoalSpan).coerceIn(0f, 1f)
        } else 0f

        val startLocalDate = runCatching { LocalDate.parse(settings.goalStartDate) }.getOrDefault(LocalDate.now())
        val daysElapsed = ChronoUnit.DAYS.between(startLocalDate, LocalDate.now()).coerceAtLeast(0L)

        BodyUiState(
            selectedRange = range,
            selectedMetric = metric,
            allRecordsDesc = ascRecords.reversed(),
            trendPoints = filteredPoints,
            latestWeightKg = latestWeightInfo?.value,
            latestWeightDate = latestWeightInfo?.date,
            heightCm = settings.heightCm,
            bmi = bmi,
            bmiCategory = bmiCat,
            initialWeightKg = settings.initialWeightKg,
            targetWeightKg = settings.targetWeightKg,
            goalStartDate = settings.goalStartDate,
            daysSinceGoalStart = daysElapsed,
            weightChangeFromInitial = currentW - settings.initialWeightKg,
            goalProgressFraction = progressFraction,
            latestByMetric = latestMap
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), BodyUiState())

    fun selectRange(range: BodyTimeRange) {
        rangeFlow.value = range
    }

    fun selectMetric(metric: BodyMetricType) {
        metricFlow.value = metric
    }

    fun saveBodyRecord(
        date: LocalDate,
        weightKg: Float?,
        bodyFatPercent: Float?,
        chestCm: Float?,
        waistCm: Float?,
        hipCm: Float?,
        armCm: Float?,
        thighCm: Float?,
        note: String
    ) {
        if (weightKg == null && bodyFatPercent == null && chestCm == null &&
            waistCm == null && hipCm == null && armCm == null && thighCm == null
        ) return
        viewModelScope.launch {
            repo.addOrUpdateBodyRecord(
                BodyRecordEntity(
                    date = date.toString(),
                    weightKg = weightKg,
                    bodyFatPercent = bodyFatPercent,
                    chestCm = chestCm,
                    waistCm = waistCm,
                    hipCm = hipCm,
                    armCm = armCm,
                    thighCm = thighCm,
                    note = note.trim()
                )
            )
        }
    }

    fun deleteRecord(id: Long) {
        viewModelScope.launch { repo.deleteBodyRecord(id) }
    }

    fun updateWeightGoal(initialWeightKg: Float, targetWeightKg: Float) {
        viewModelScope.launch {
            prefs.updateWeightGoals(
                initialWeightKg = initialWeightKg,
                targetWeightKg = targetWeightKg,
                startDate = uiState.value.goalStartDate
            )
        }
    }

    companion object {
        fun factory(container: AppContainer): ViewModelProvider.Factory =
            object : ViewModelProvider.Factory {
                @Suppress("UNCHECKED_CAST")
                override fun <T : ViewModel> create(modelClass: Class<T>): T =
                    BodyViewModel(container) as T
            }
    }
}
