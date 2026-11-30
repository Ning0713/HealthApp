package com.ningfive.healthapp.ui.screen.fasting

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.ningfive.healthapp.data.local.entity.FastingPlan
import com.ningfive.healthapp.data.local.entity.FastingSessionEntity
import com.ningfive.healthapp.data.local.entity.FastingStatus
import com.ningfive.healthapp.di.AppContainer
import com.ningfive.healthapp.worker.NotificationHelper
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class FastingUiState(
    val activeSession: FastingSessionEntity? = null,
    val historySessions: List<FastingSessionEntity> = emptyList(),
    val selectedPlan: FastingPlan = FastingPlan.P16_8,
    val customHours: Int = 16,
    val completedCount: Int = 0,
    val totalCompletedHours: Float = 0f,
    val reminderEnabled: Boolean = true
) {
    val effectiveFastingHours: Int
        get() = if (selectedPlan == FastingPlan.CUSTOM) customHours else selectedPlan.fastingHours
}

class FastingViewModel(private val container: AppContainer) : ViewModel() {

    private val repo = container.healthRepository
    private val prefs = container.preferences
    private val appContext = container.appContext

    val uiState: StateFlow<FastingUiState> = combine(
        repo.observeActiveFasting(),
        repo.observeAllFastingSessions(),
        prefs.settingsFlow
    ) { active, all, settings ->
        val completed = all.filter { it.status == FastingStatus.COMPLETED.name }
        val totalHours = completed.sumOf { s ->
            val end = s.endTimeMillis ?: s.plannedEndTimeMillis
            ((end - s.startTimeMillis).coerceAtLeast(0L) / 3_600_000.0)
        }.toFloat()
        FastingUiState(
            activeSession = active,
            historySessions = all.filter { it.status != FastingStatus.ACTIVE.name },
            selectedPlan = FastingPlan.fromCode(settings.defaultFastingPlanCode),
            customHours = settings.customFastingHours,
            completedCount = completed.size,
            totalCompletedHours = totalHours,
            reminderEnabled = settings.fastingReminderEnabled
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), FastingUiState())

    fun selectPlan(plan: FastingPlan, customHours: Int = uiState.value.customHours) {
        viewModelScope.launch {
            val safeHours = customHours.coerceIn(4, 36)
            prefs.updateFastingPlan(plan.code, safeHours)
        }
    }

    fun startFasting(startMillis: Long = System.currentTimeMillis()) {
        viewModelScope.launch {
            val st = uiState.value
            val planCode = if (st.selectedPlan == FastingPlan.CUSTOM) {
                "${st.customHours}-${(24 - st.customHours).coerceAtLeast(0)}"
            } else {
                st.selectedPlan.code
            }
            val session = repo.startFasting(planCode, st.effectiveFastingHours, startMillis)
            if (st.reminderEnabled) {
                NotificationHelper.scheduleFastingEndReminder(
                    appContext,
                    session.plannedEndTimeMillis,
                    session.planType
                )
            }
        }
    }

    fun adjustActiveStartTime(deltaMinutes: Long) {
        val active = uiState.value.activeSession ?: return
        viewModelScope.launch {
            val newStart = (active.startTimeMillis + deltaMinutes * 60_000L)
                .coerceAtMost(System.currentTimeMillis())
            val updated = repo.updateActiveFastingTimes(active, newStart, active.targetFastingHours)
            if (uiState.value.reminderEnabled) {
                NotificationHelper.scheduleFastingEndReminder(
                    appContext,
                    updated.plannedEndTimeMillis,
                    updated.planType
                )
            }
        }
    }

    fun finishActiveFasting() {
        val active = uiState.value.activeSession ?: return
        viewModelScope.launch {
            val now = System.currentTimeMillis()
            val completed = (now - active.startTimeMillis) >= (active.targetFastingHours * 3_600_000L * 0.8).toLong()
            repo.finishFasting(active, now, completed)
            NotificationHelper.cancelFastingEndReminder(appContext)
        }
    }

    fun deleteHistorySession(id: Long) {
        viewModelScope.launch { repo.deleteFastingSession(id) }
    }

    companion object {
        fun factory(container: AppContainer): ViewModelProvider.Factory =
            object : ViewModelProvider.Factory {
                @Suppress("UNCHECKED_CAST")
                override fun <T : ViewModel> create(modelClass: Class<T>): T =
                    FastingViewModel(container) as T
            }
    }
}
