package com.ningfive.healthapp.ui.screen.profile

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.ningfive.healthapp.data.ai.AiGeneratedExerciseResult
import com.ningfive.healthapp.data.ai.AiGeneratedFoodResult
import com.ningfive.healthapp.data.ai.AiVisionConfig
import com.ningfive.healthapp.data.local.db.FoodCatalogLoader
import com.ningfive.healthapp.data.local.entity.ExerciseItemEntity
import com.ningfive.healthapp.data.local.entity.FoodItemEntity
import com.ningfive.healthapp.data.update.AppReleaseInfo
import com.ningfive.healthapp.data.update.UpdateCheckResult
import com.ningfive.healthapp.di.AppContainer
import com.ningfive.healthapp.domain.model.UserProfileSettings
import com.ningfive.healthapp.worker.NotificationHelper
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.io.File
import java.util.Locale

data class ProfileUiState(
    val settings: UserProfileSettings = UserProfileSettings(),
    val latestWeightKg: Float = 75f,
    val totalFoodCount: Int = 0,
    val customFoods: List<FoodItemEntity> = emptyList(),
    val customExercises: List<ExerciseItemEntity> = emptyList(),
    val isTestingAi: Boolean = false,
    val aiTestResultSuccess: Boolean? = null,
    val aiTestMessage: String? = null,
    val isCheckingUpdate: Boolean = false,
    val updateHintMessage: String? = null,
    val availableRelease: AppReleaseInfo? = null,
    val isDownloadingUpdate: Boolean = false,
    val downloadProgress: Float = 0f,
    val downloadStatusText: String = "",
    val downloadedApkFile: File? = null,
    val updateDownloadError: String? = null,
    val statusMessage: String? = null
)

class ProfileViewModel(private val container: AppContainer) : ViewModel() {

    private val repo = container.healthRepository
    private val prefs = container.preferences
    private val syncRepo = container.workoutSyncRepository
    private val backupRepo = container.backupRepository
    private val visionClient = container.openAiVisionClient
    val updateManager = container.appUpdateManager
    private val appContext = container.appContext

    private val transientState = MutableStateFlow(TransientState())

    private val libraryFlow = combine(
        repo.observeAllFoods(),
        repo.observeCustomFoods(),
        repo.observeCustomExercises()
    ) { allFoods, customFoods, customExercises ->
        Triple(allFoods.size, customFoods, customExercises)
    }

    val uiState: StateFlow<ProfileUiState> = combine(
        prefs.settingsFlow,
        repo.observeLatestWeightRecord(),
        libraryFlow,
        transientState
    ) { settings, latestW, lib, t ->
        ProfileUiState(
            settings = settings,
            latestWeightKg = latestW?.weightKg ?: settings.initialWeightKg,
            totalFoodCount = lib.first,
            customFoods = lib.second,
            customExercises = lib.third,
            isTestingAi = t.isTestingAi,
            aiTestResultSuccess = t.aiTestSuccess,
            aiTestMessage = t.aiTestMessage,
            isCheckingUpdate = t.isCheckingUpdate,
            updateHintMessage = t.updateHintMessage,
            availableRelease = t.availableRelease,
            isDownloadingUpdate = t.isDownloadingUpdate,
            downloadProgress = t.downloadProgress,
            downloadStatusText = t.downloadStatusText,
            downloadedApkFile = t.downloadedApkFile,
            updateDownloadError = t.updateDownloadError,
            statusMessage = t.statusMessage
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), ProfileUiState())

    fun saveSettings(updated: UserProfileSettings) {
        viewModelScope.launch {
            prefs.updateSettings(updated)
            NotificationHelper.updateWaterReminder(appContext, updated.waterReminderEnabled)
            transientState.update { it.copy(statusMessage = "设置已保存") }
        }
    }

    fun updateAppFontScale(scale: Float) {
        val stepped = (kotlin.math.round(scale * 20f) / 20f)
        val clamped = UserProfileSettings.clampFontScale(stepped)
        val pct = kotlin.math.round(clamped * 100f).toInt()
        viewModelScope.launch {
            prefs.updateAppFontScale(clamped)
            transientState.update {
                it.copy(
                    statusMessage = if (pct == 100) {
                        "已恢复默认字体大小（100%）"
                    } else {
                        "应用内字体大小已调整为 ${pct}%"
                    }
                )
            }
        }
    }

    fun saveAiVisionConfig(config: AiVisionConfig) {
        viewModelScope.launch {
            prefs.updateAiVisionConfig(config)
            transientState.update {
                it.copy(
                    statusMessage = "AI 视觉识图配置已保存（${config.providerPreset.shortName} · ${config.modelName.trim()}）"
                )
            }
        }
    }

    fun testAiConnection(config: AiVisionConfig) {
        viewModelScope.launch {
            transientState.update {
                it.copy(isTestingAi = true, aiTestSuccess = null, aiTestMessage = null)
            }
            val result = visionClient.testConnection(config)
            result.fold(
                onSuccess = { msg ->
                    transientState.update {
                        it.copy(isTestingAi = false, aiTestSuccess = true, aiTestMessage = msg)
                    }
                },
                onFailure = { err ->
                    transientState.update {
                        it.copy(
                            isTestingAi = false,
                            aiTestSuccess = false,
                            aiTestMessage = err.localizedMessage ?: "连接测试失败，请检查接口地址与密钥"
                        )
                    }
                }
            )
        }
    }

    fun clearAiTestResult() {
        transientState.update { it.copy(aiTestSuccess = null, aiTestMessage = null) }
    }

    suspend fun analyzeFoodByText(description: String): Result<AiGeneratedFoodResult> =
        visionClient.analyzeFoodByText(uiState.value.settings.aiVisionConfig, description)

    suspend fun analyzeExerciseByText(description: String): Result<AiGeneratedExerciseResult> =
        visionClient.analyzeExerciseByText(uiState.value.settings.aiVisionConfig, description)

    fun checkForUpdates(currentVersionName: String) {
        if (transientState.value.isCheckingUpdate) return
        viewModelScope.launch {
            transientState.update {
                it.copy(
                    isCheckingUpdate = true,
                    updateHintMessage = null,
                    updateDownloadError = null,
                    downloadedApkFile = null,
                    downloadProgress = 0f,
                    downloadStatusText = ""
                )
            }
            val result = updateManager.checkForUpdate(currentVersionName)
            result.fold(
                onSuccess = { outcome ->
                    when (outcome) {
                        is UpdateCheckResult.UpdateAvailable -> {
                            transientState.update {
                                it.copy(
                                    isCheckingUpdate = false,
                                    availableRelease = outcome.release,
                                    updateHintMessage = "发现新版本 ${outcome.release.tagName}"
                                )
                            }
                        }
                        is UpdateCheckResult.UpToDate -> {
                            transientState.update {
                                it.copy(
                                    isCheckingUpdate = false,
                                    availableRelease = null,
                                    updateHintMessage = "当前已是最新版本 v${outcome.currentVersion}",
                                    statusMessage = "当前已是最新版本（v${outcome.currentVersion}）"
                                )
                            }
                        }
                        is UpdateCheckResult.NoReleasesYet -> {
                            transientState.update {
                                it.copy(
                                    isCheckingUpdate = false,
                                    availableRelease = null,
                                    updateHintMessage = "GitHub 仓库暂未发布新版本 Release",
                                    statusMessage = "GitHub 仓库暂未检测到 Release 版本"
                                )
                            }
                        }
                    }
                },
                onFailure = { err ->
                    val msg = err.localizedMessage ?: "检测更新失败，请检查网络连接"
                    transientState.update {
                        it.copy(
                            isCheckingUpdate = false,
                            updateHintMessage = msg,
                            statusMessage = msg
                        )
                    }
                }
            )
        }
    }

    fun startDownloadUpdate(release: AppReleaseInfo) {
        if (transientState.value.isDownloadingUpdate) return
        viewModelScope.launch {
            transientState.update {
                it.copy(
                    isDownloadingUpdate = true,
                    downloadProgress = 0f,
                    downloadStatusText = "正在连接 GitHub 下载服务器...",
                    updateDownloadError = null,
                    downloadedApkFile = null
                )
            }
            val result = updateManager.downloadApk(appContext, release) { downloaded, total ->
                val pct = if (total > 0L) (downloaded.toFloat() / total.toFloat()).coerceIn(0f, 1f) else 0f
                val dlMb = String.format(Locale.US, "%.1f", downloaded / 1048576.0)
                val totalText = if (total > 0L) {
                    val totMb = String.format(Locale.US, "%.1f", total / 1048576.0)
                    "$dlMb / $totMb MB (${(pct * 100).toInt()}%)"
                } else {
                    "已下载 $dlMb MB"
                }
                transientState.update {
                    it.copy(downloadProgress = pct, downloadStatusText = totalText)
                }
            }
            result.fold(
                onSuccess = { apkFile ->
                    transientState.update {
                        it.copy(
                            isDownloadingUpdate = false,
                            downloadProgress = 1f,
                            downloadStatusText = "安装包下载完成，点击立即安装",
                            downloadedApkFile = apkFile,
                            updateDownloadError = null
                        )
                    }
                },
                onFailure = { err ->
                    transientState.update {
                        it.copy(
                            isDownloadingUpdate = false,
                            updateDownloadError = err.localizedMessage ?: "安装包下载失败，可改用浏览器下载"
                        )
                    }
                }
            )
        }
    }

    fun dismissUpdateDialog() {
        if (transientState.value.isDownloadingUpdate) return
        transientState.update {
            it.copy(
                availableRelease = null,
                downloadProgress = 0f,
                downloadStatusText = "",
                updateDownloadError = null,
                downloadedApkFile = null
            )
        }
    }

    fun importFoodPackJson(rawJson: String) {
        viewModelScope.launch {
            val result = runCatching {
                val items = FoodCatalogLoader.parseCatalogJson(rawJson, isCustom = true)
                if (items.isEmpty()) {
                    throw IllegalArgumentException("未解析到有效食物条目，请确认 JSON 包含 name 与 kcalPer100g 字段")
                }
                val added = repo.importCustomFoodPack(items)
                added to items.size
            }
            val msg = result.fold(
                onSuccess = { (added, total) ->
                    "食物包导入完成：识别 $total 项，新增入库 $added 项（已自动去重）"
                },
                onFailure = { err ->
                    "食物包导入失败：${err.localizedMessage ?: "JSON 格式无效"}"
                }
            )
            transientState.update { it.copy(statusMessage = msg) }
        }
    }

    fun importWorkoutXml(xmlContent: String) {
        viewModelScope.launch {
            val result = runCatching { syncRepo.importFromWorkoutFile(xmlContent) }
            val msg = result.fold(
                onSuccess = { (ins, upd) ->
                    if (ins == 0 && upd == 0) "未在文件中识别到有效 .tcx / .gpx 运动记录"
                    else "导入成功：新增 $ins 条，更新 $upd 条运动记录"
                },
                onFailure = { "文件解析失败：${it.localizedMessage ?: "格式不支持"}" }
            )
            transientState.update { it.copy(statusMessage = msg) }
        }
    }

    suspend fun exportBackupJson(): String = backupRepo.exportJson()

    fun importBackupJson(rawJson: String) {
        viewModelScope.launch {
            val result = runCatching { backupRepo.importJson(rawJson) }
            val msg = result.fold(
                onSuccess = { count -> "恢复成功，共还原 $count 条历史记录与个人目标设置" },
                onFailure = { "备份恢复失败：${it.localizedMessage ?: "JSON 格式无效"}" }
            )
            transientState.update { it.copy(statusMessage = msg) }
        }
    }

    fun saveCustomFood(item: FoodItemEntity) {
        viewModelScope.launch {
            val clean = item.copy(
                name = item.name.trim(),
                brand = item.brand.trim(),
                defaultUnitName = item.defaultUnitName.trim().ifBlank { "份" },
                gramsPerUnit = item.gramsPerUnit.coerceAtLeast(1f),
                kcalPer100g = item.kcalPer100g.coerceAtLeast(0f),
                carbsPer100g = item.carbsPer100g.coerceAtLeast(0f),
                proteinPer100g = item.proteinPer100g.coerceAtLeast(0f),
                fatPer100g = item.fatPer100g.coerceAtLeast(0f),
                fiberPer100g = item.fiberPer100g.coerceAtLeast(0f),
                mineralsPer100g = item.mineralsPer100g.coerceAtLeast(0f),
                vitaminsPer100g = item.vitaminsPer100g.coerceAtLeast(0f),
                isCustom = true
            )
            if (clean.id > 0L) {
                repo.updateFood(clean)
                transientState.update { it.copy(statusMessage = "已保存「${clean.name}」的修改") }
            } else {
                repo.saveCustomFood(clean)
                transientState.update { it.copy(statusMessage = "已新建自定义食物「${clean.name}」") }
            }
        }
    }

    fun deleteCustomFood(item: FoodItemEntity) {
        viewModelScope.launch {
            repo.deleteFood(item)
            transientState.update { it.copy(statusMessage = "已删除「${item.name}」") }
        }
    }

    fun saveCustomExercise(item: ExerciseItemEntity) {
        viewModelScope.launch {
            val clean = item.copy(
                name = item.name.trim(),
                metValue = item.metValue.coerceIn(1f, 25f),
                isCustom = true
            )
            if (clean.id > 0L) {
                repo.updateExercise(clean)
                transientState.update { it.copy(statusMessage = "已保存「${clean.name}」的修改") }
            } else {
                repo.saveCustomExercise(clean)
                transientState.update { it.copy(statusMessage = "已新建自定义运动「${clean.name}」") }
            }
        }
    }

    fun deleteCustomExercise(item: ExerciseItemEntity) {
        viewModelScope.launch {
            repo.deleteExercise(item)
            transientState.update { it.copy(statusMessage = "已删除「${item.name}」") }
        }
    }

    fun clearMessage() {
        transientState.update { it.copy(statusMessage = null) }
    }

    private data class TransientState(
        val isTestingAi: Boolean = false,
        val aiTestSuccess: Boolean? = null,
        val aiTestMessage: String? = null,
        val isCheckingUpdate: Boolean = false,
        val updateHintMessage: String? = null,
        val availableRelease: AppReleaseInfo? = null,
        val isDownloadingUpdate: Boolean = false,
        val downloadProgress: Float = 0f,
        val downloadStatusText: String = "",
        val downloadedApkFile: File? = null,
        val updateDownloadError: String? = null,
        val statusMessage: String? = null
    )

    companion object {
        fun factory(container: AppContainer): ViewModelProvider.Factory =
            object : ViewModelProvider.Factory {
                @Suppress("UNCHECKED_CAST")
                override fun <T : ViewModel> create(modelClass: Class<T>): T =
                    ProfileViewModel(container) as T
            }
    }
}
