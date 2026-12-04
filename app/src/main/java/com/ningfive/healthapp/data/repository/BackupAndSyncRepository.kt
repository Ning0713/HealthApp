package com.ningfive.healthapp.data.repository

import com.ningfive.healthapp.data.local.db.HealthDatabase
import com.ningfive.healthapp.data.local.entity.BodyRecordEntity
import com.ningfive.healthapp.data.local.entity.ExerciseCategory
import com.ningfive.healthapp.data.local.entity.ExerciseItemEntity
import com.ningfive.healthapp.data.local.entity.ExerciseLogEntity
import com.ningfive.healthapp.data.local.entity.FastingSessionEntity
import com.ningfive.healthapp.data.local.entity.FoodItemEntity
import com.ningfive.healthapp.data.local.entity.FoodLogEntity
import com.ningfive.healthapp.data.local.entity.WaterLogEntity
import com.ningfive.healthapp.data.preferences.UserPreferencesRepository
import com.ningfive.healthapp.data.workout.WorkoutFileImporter
import com.ningfive.healthapp.domain.matcher.CatalogMatcher
import com.ningfive.healthapp.domain.model.UserProfileSettings
import kotlinx.coroutines.flow.first
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import kotlin.math.roundToInt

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
    private val prefs: UserPreferencesRepository,
    private val healthRepository: HealthRepository? = null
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
        // Ensure all imported logs are linked to local or custom libraries
        healthRepository?.reconcileOrphanLogsWithCatalog(payload.settings.initialWeightKg)
        return payload.foodLogs.size +
            payload.exerciseLogs.size +
            payload.waterLogs.size +
            payload.bodyRecords.size +
            payload.fastingSessions.size
    }
}

data class PendingWorkoutExerciseDraft(
    val sourceSportName: String,
    val name: String,
    val category: ExerciseCategory,
    val metValue: Float,
    val recordCount: Int
)

data class PreparedWorkoutImport(
    val matchedLogs: List<ExerciseLogEntity>,
    val unmatchedLogs: List<ExerciseLogEntity>,
    val unmatchedDrafts: List<PendingWorkoutExerciseDraft>
) {
    val totalRecords: Int get() = matchedLogs.size + unmatchedLogs.size
    val needsLibraryConfirmation: Boolean get() = unmatchedDrafts.isNotEmpty()
}

class WorkoutSyncRepository(
    private val db: HealthDatabase,
    private val prefs: UserPreferencesRepository,
    private val healthRepository: HealthRepository
) {
    suspend fun prepareWorkoutFileImport(xmlContent: String): PreparedWorkoutImport {
        val settings = prefs.settingsFlow.first()
        val weightKg = healthRepository.getLatestWeightKgOrDefault(settings.initialWeightKg)
        val parsed = WorkoutFileImporter.parseWorkoutFile(xmlContent, weightKg)
        if (parsed.isEmpty()) {
            return PreparedWorkoutImport(emptyList(), emptyList(), emptyList())
        }

        val allExercises = healthRepository.getAllExercisesSnapshot()
        val matched = mutableListOf<ExerciseLogEntity>()
        val unmatched = mutableListOf<ExerciseLogEntity>()
        val draftMap = linkedMapOf<String, MutableList<ExerciseLogEntity>>()

        for (record in parsed) {
            val hit = CatalogMatcher.matchExercise(record.exerciseName, allExercises)?.exercise
            if (hit != null) {
                matched += record.copy(
                    exerciseId = hit.id,
                    exerciseName = hit.name
                )
            } else {
                unmatched += record
                draftMap.getOrPut(record.exerciseName) { mutableListOf() } += record
            }
        }

        val safeWeight = weightKg.coerceIn(30f, 200f)
        val drafts = draftMap.map { (sportName, logs) ->
            val avgMet = logs.map { l ->
                val hours = l.durationMinutes.coerceAtLeast(1) / 60f
                if (l.caloriesBurned > 0f && hours > 0f) {
                    (l.caloriesBurned / (safeWeight * hours)).coerceIn(1.5f, 18.0f)
                } else 5.5f
            }.average().toFloat()
            PendingWorkoutExerciseDraft(
                sourceSportName = sportName,
                name = sportName,
                category = ExerciseCategory.CARDIO,
                metValue = (avgMet * 10f).roundToInt() / 10f,
                recordCount = logs.size
            )
        }
        return PreparedWorkoutImport(
            matchedLogs = matched,
            unmatchedLogs = unmatched,
            unmatchedDrafts = drafts
        )
    }

    suspend fun commitPreparedWorkoutImport(
        prepared: PreparedWorkoutImport,
        confirmedBySourceSport: Map<String, ExerciseItemEntity>
    ): Pair<Int, Int> {
        val persistedBySource = mutableMapOf<String, ExerciseItemEntity>()
        for ((sourceSport, item) in confirmedBySourceSport) {
            persistedBySource[sourceSport] = if (item.id > 0L) {
                item
            } else {
                healthRepository.findOrCreateCustomExercise(item)
            }
        }

        val resolvedUnmatched = prepared.unmatchedLogs.mapNotNull { log ->
            val ex = persistedBySource[log.exerciseName] ?: return@mapNotNull null
            log.copy(exerciseId = ex.id, exerciseName = ex.name)
        }
        return upsertExternalWorkouts(prepared.matchedLogs + resolvedUnmatched)
    }

    suspend fun importFromWorkoutFile(xmlContent: String): Pair<Int, Int> {
        val prepared = prepareWorkoutFileImport(xmlContent)
        if (prepared.totalRecords == 0) return 0 to 0
        val autoConfirmed = prepared.unmatchedDrafts.associate { draft ->
            draft.sourceSportName to ExerciseItemEntity(
                name = draft.name,
                category = draft.category.name,
                metValue = draft.metValue,
                isCustom = true
            )
        }
        return commitPreparedWorkoutImport(prepared, autoConfirmed)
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
                    item.exerciseId?.let { dao.incrementUseCount(it) }
                    inserted++
                }
            } else {
                dao.insertLog(item)
                item.exerciseId?.let { dao.incrementUseCount(it) }
                inserted++
            }
        }
        return inserted to updated
    }
}
