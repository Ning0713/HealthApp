package com.ningfive.healthapp.data.repository

import com.ningfive.healthapp.data.local.db.HealthDatabase
import com.ningfive.healthapp.data.local.entity.BodyRecordEntity
import com.ningfive.healthapp.data.local.entity.ExerciseItemEntity
import com.ningfive.healthapp.data.local.entity.ExerciseLogEntity
import com.ningfive.healthapp.data.local.entity.FastingSessionEntity
import com.ningfive.healthapp.data.local.entity.FoodItemEntity
import com.ningfive.healthapp.data.local.entity.FoodLogEntity
import com.ningfive.healthapp.data.local.entity.WaterLogEntity
import com.ningfive.healthapp.data.preferences.UserPreferencesRepository
import com.ningfive.healthapp.data.workout.WorkoutFileImporter
import com.ningfive.healthapp.domain.model.UserProfileSettings
import kotlinx.coroutines.flow.first
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

@Serializable
data class HealthBackupPayload(
    val schemaVersion: Int = 2,
    val exportedAtMillis: Long = System.currentTimeMillis(),
    val settings: UserProfileSettings,
    val customFoods: List<FoodItemEntity> = emptyList(),
    val foodLogs: List<FoodLogEntity> = emptyList(),
    val customExercises: List<ExerciseItemEntity> = emptyList(),
    val exerciseLogs: List<ExerciseLogEntity> = emptyList(),
    val waterLogs: List<WaterLogEntity> = emptyList(),
    val bodyRecords: List<BodyRecordEntity> = emptyList(),
    val fastingSessions: List<FastingSessionEntity> = emptyList()
)

object BackupSerializer {
    private val json = Json {
        prettyPrint = true
        ignoreUnknownKeys = true
        encodeDefaults = true
    }

    /** Always clears sensitive API keys before serialization. */
    fun sanitizePayload(payload: HealthBackupPayload): HealthBackupPayload =
        payload.copy(
            settings = payload.settings.copy(
                aiVisionConfig = payload.settings.aiVisionConfig.scrubbedForBackup()
            )
        )

    fun encode(payload: HealthBackupPayload): String = json.encodeToString(sanitizePayload(payload))

    fun decode(rawJson: String): HealthBackupPayload = json.decodeFromString(rawJson)
}

class BackupRepository(
    private val db: HealthDatabase,
    private val prefs: UserPreferencesRepository
) {
    suspend fun exportJson(): String {
        val dao = db.backupDao()
        val currentSettings = prefs.settingsFlow.first()
        val payload = HealthBackupPayload(
            schemaVersion = 2,
            settings = currentSettings.copy(
                aiVisionConfig = currentSettings.aiVisionConfig.scrubbedForBackup()
            ),
            customFoods = dao.getCustomFoods(),
            foodLogs = dao.getAllFoodLogs(),
            customExercises = dao.getCustomExercises(),
            exerciseLogs = dao.getAllExerciseLogs(),
            waterLogs = dao.getAllWaterLogs(),
            bodyRecords = dao.getAllBodyRecords(),
            fastingSessions = dao.getAllFastingSessions()
        )
        return BackupSerializer.encode(payload)
    }

    suspend fun importJson(rawJson: String): Int {
        val payload = BackupSerializer.decode(rawJson)
        val existingSettings = prefs.settingsFlow.first()
        db.backupDao().replaceAllUserData(
            customFoods = payload.customFoods,
            foodLogs = payload.foodLogs,
            customExercises = payload.customExercises,
            exerciseLogs = payload.exerciseLogs,
            waterLogs = payload.waterLogs,
            bodyRecords = payload.bodyRecords,
            fastingSessions = payload.fastingSessions
        )
        // Preserve local API key when imported backup had apiKey scrubbed
        val mergedAiConfig = if (payload.settings.aiVisionConfig.apiKey.isBlank()) {
            payload.settings.aiVisionConfig.copy(apiKey = existingSettings.aiVisionConfig.apiKey)
        } else {
            payload.settings.aiVisionConfig
        }
        prefs.updateSettings(payload.settings.copy(aiVisionConfig = mergedAiConfig))
        return payload.foodLogs.size +
            payload.exerciseLogs.size +
            payload.waterLogs.size +
            payload.bodyRecords.size +
            payload.fastingSessions.size
    }
}

class WorkoutSyncRepository(
    private val db: HealthDatabase,
    private val prefs: UserPreferencesRepository,
    private val healthRepository: HealthRepository
) {
    suspend fun importFromWorkoutFile(xmlContent: String): Pair<Int, Int> {
        val settings = prefs.settingsFlow.first()
        val weightKg = healthRepository.getLatestWeightKgOrDefault(settings.initialWeightKg)
        val parsed = WorkoutFileImporter.parseWorkoutFile(xmlContent, weightKg)
        return upsertExternalWorkouts(parsed)
    }

    private suspend fun upsertExternalWorkouts(records: List<ExerciseLogEntity>): Pair<Int, Int> {
        var inserted = 0
        var updated = 0
        val dao = db.exerciseDao()
        for (item in records) {
            val extId = item.externalRecordId
            if (extId != null) {
                val existing = dao.findByExternalRecordId(extId)
                if (existing != null) {
                    dao.updateLog(item.copy(id = existing.id))
                    updated++
                } else {
                    dao.insertLog(item)
                    inserted++
                }
            } else {
                dao.insertLog(item)
                inserted++
            }
        }
        return inserted to updated
    }
}
