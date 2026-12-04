package com.ningfive.healthapp.di

import android.content.Context
import com.ningfive.healthapp.data.ai.OpenAiVisionClient
import com.ningfive.healthapp.data.local.db.FoodCatalogLoader
import com.ningfive.healthapp.data.local.db.HealthDatabase
import com.ningfive.healthapp.data.preferences.UserPreferencesRepository
import com.ningfive.healthapp.data.repository.BackupRepository
import com.ningfive.healthapp.data.repository.HealthRepository
import com.ningfive.healthapp.data.repository.WorkoutSyncRepository
import com.ningfive.healthapp.data.update.AppUpdateManager

class AppContainer(context: Context) {
    val appContext: Context = context.applicationContext
    val database: HealthDatabase = HealthDatabase.create(appContext)
    val preferences: UserPreferencesRepository = UserPreferencesRepository(appContext)
    val openAiVisionClient: OpenAiVisionClient = OpenAiVisionClient()
    val appUpdateManager: AppUpdateManager = AppUpdateManager()
    val healthRepository: HealthRepository = HealthRepository(
        db = database,
        catalogProvider = { FoodCatalogLoader.loadBuiltInCatalog(appContext) }
    )
    val backupRepository: BackupRepository = BackupRepository(
        db = database,
        prefs = preferences,
        healthRepository = healthRepository
    )
    val workoutSyncRepository: WorkoutSyncRepository = WorkoutSyncRepository(
        db = database,
        prefs = preferences,
        healthRepository = healthRepository
    )
}
