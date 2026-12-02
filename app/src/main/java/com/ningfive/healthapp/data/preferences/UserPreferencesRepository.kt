package com.ningfive.healthapp.data.preferences

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.ningfive.healthapp.data.ai.AiProviderPreset
import com.ningfive.healthapp.data.ai.AiVisionConfig
import com.ningfive.healthapp.domain.model.ActivityLevel
import com.ningfive.healthapp.domain.model.Gender
import com.ningfive.healthapp.domain.model.GoalMode
import com.ningfive.healthapp.domain.model.NutritionRange
import com.ningfive.healthapp.domain.model.NutritionTargets
import com.ningfive.healthapp.domain.model.UserProfileSettings
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import java.time.LocalDate

private val Context.healthPrefsDataStore: DataStore<Preferences> by preferencesDataStore(
    name = "health_user_preferences"
)

class UserPreferencesRepository(private val context: Context) {

    private object Keys {
        val NICKNAME = stringPreferencesKey("nickname")
        val GENDER = stringPreferencesKey("gender")
        val AGE = intPreferencesKey("age")
        val HEIGHT_CM = floatPreferencesKey("height_cm")
        val ACTIVITY_LEVEL = stringPreferencesKey("activity_level")
        val GOAL_MODE = stringPreferencesKey("goal_mode")
        val INITIAL_WEIGHT_KG = floatPreferencesKey("initial_weight_kg")
        val TARGET_WEIGHT_KG = floatPreferencesKey("target_weight_kg")
        val GOAL_START_DATE = stringPreferencesKey("goal_start_date")

        val DAILY_CALORIE_BUDGET = intPreferencesKey("daily_calorie_budget")
        val FAT_MIN = floatPreferencesKey("fat_min")
        val FAT_MAX = floatPreferencesKey("fat_max")
        val CARBS_MIN = floatPreferencesKey("carbs_min")
        val CARBS_MAX = floatPreferencesKey("carbs_max")
        val PROTEIN_MIN = floatPreferencesKey("protein_min")
        val PROTEIN_MAX = floatPreferencesKey("protein_max")
        val FIBER_MIN = floatPreferencesKey("fiber_min")
        val FIBER_MAX = floatPreferencesKey("fiber_max")
        val MINERALS_MIN = floatPreferencesKey("minerals_min")
        val MINERALS_MAX = floatPreferencesKey("minerals_max")
        val VITAMINS_MIN = floatPreferencesKey("vitamins_min")
        val VITAMINS_MAX = floatPreferencesKey("vitamins_max")

        val DAILY_WATER_GOAL_ML = intPreferencesKey("daily_water_goal_ml")
        val WATER_CUP_PRESETS = stringPreferencesKey("water_cup_presets")
        val INCLUDE_EXERCISE_IN_BUDGET = booleanPreferencesKey("include_exercise_in_budget")
        val DEFAULT_FASTING_PLAN = stringPreferencesKey("default_fasting_plan")
        val CUSTOM_FASTING_HOURS = intPreferencesKey("custom_fasting_hours")
        val FASTING_REMINDER_ENABLED = booleanPreferencesKey("fasting_reminder_enabled")
        val WATER_REMINDER_ENABLED = booleanPreferencesKey("water_reminder_enabled")
        val APP_FONT_SCALE = floatPreferencesKey("app_font_scale")

        val AI_PROVIDER_ID = stringPreferencesKey("ai_provider_id")
        val AI_BASE_URL = stringPreferencesKey("ai_base_url")
        val AI_API_KEY = stringPreferencesKey("ai_api_key")
        val AI_MODEL_NAME = stringPreferencesKey("ai_model_name")
    }

    val settingsFlow: Flow<UserProfileSettings> = context.healthPrefsDataStore.data.map { prefs ->
        val defaultTargets = NutritionTargets()
        val cups = prefs[Keys.WATER_CUP_PRESETS]
            ?.split(",")
            ?.mapNotNull { it.trim().toIntOrNull() }
            ?.filter { it > 0 }
            ?.takeIf { it.isNotEmpty() }
            ?: listOf(150, 250, 350, 500)

        UserProfileSettings(
            nickname = prefs[Keys.NICKNAME] ?: "健康记录者",
            gender = prefs[Keys.GENDER]?.let { runCatching { Gender.valueOf(it) }.getOrNull() } ?: Gender.MALE,
            age = prefs[Keys.AGE] ?: 25,
            heightCm = prefs[Keys.HEIGHT_CM] ?: 175f,
            activityLevel = prefs[Keys.ACTIVITY_LEVEL]?.let { runCatching { ActivityLevel.valueOf(it) }.getOrNull() }
                ?: ActivityLevel.LIGHT,
            goalMode = prefs[Keys.GOAL_MODE]?.let { runCatching { GoalMode.valueOf(it) }.getOrNull() }
                ?: GoalMode.LOSE_FAT,
            initialWeightKg = prefs[Keys.INITIAL_WEIGHT_KG] ?: 75f,
            targetWeightKg = prefs[Keys.TARGET_WEIGHT_KG] ?: 68f,
            goalStartDate = prefs[Keys.GOAL_START_DATE] ?: LocalDate.now().toString(),
            nutritionTargets = NutritionTargets(
                dailyCalorieBudget = prefs[Keys.DAILY_CALORIE_BUDGET] ?: defaultTargets.dailyCalorieBudget,
                fatRange = NutritionRange(
                    prefs[Keys.FAT_MIN] ?: defaultTargets.fatRange.minG,
                    prefs[Keys.FAT_MAX] ?: defaultTargets.fatRange.maxG
                ),
                carbsRange = NutritionRange(
                    prefs[Keys.CARBS_MIN] ?: defaultTargets.carbsRange.minG,
                    prefs[Keys.CARBS_MAX] ?: defaultTargets.carbsRange.maxG
                ),
                proteinRange = NutritionRange(
                    prefs[Keys.PROTEIN_MIN] ?: defaultTargets.proteinRange.minG,
                    prefs[Keys.PROTEIN_MAX] ?: defaultTargets.proteinRange.maxG
                ),
                fiberRange = NutritionRange(
                    prefs[Keys.FIBER_MIN] ?: defaultTargets.fiberRange.minG,
                    prefs[Keys.FIBER_MAX] ?: defaultTargets.fiberRange.maxG
                ),
                mineralsRange = NutritionRange(
                    prefs[Keys.MINERALS_MIN] ?: defaultTargets.mineralsRange.minG,
                    prefs[Keys.MINERALS_MAX] ?: defaultTargets.mineralsRange.maxG
                ),
                vitaminsRange = NutritionRange(
                    prefs[Keys.VITAMINS_MIN] ?: defaultTargets.vitaminsRange.minG,
                    prefs[Keys.VITAMINS_MAX] ?: defaultTargets.vitaminsRange.maxG
                )
            ),
            dailyWaterGoalMl = prefs[Keys.DAILY_WATER_GOAL_ML] ?: 2000,
            waterCupPresets = cups,
            includeExerciseInBudget = prefs[Keys.INCLUDE_EXERCISE_IN_BUDGET] ?: true,
            defaultFastingPlanCode = prefs[Keys.DEFAULT_FASTING_PLAN] ?: "16-8",
            customFastingHours = prefs[Keys.CUSTOM_FASTING_HOURS] ?: 16,
            fastingReminderEnabled = prefs[Keys.FASTING_REMINDER_ENABLED] ?: true,
            waterReminderEnabled = prefs[Keys.WATER_REMINDER_ENABLED] ?: false,
            appFontScale = UserProfileSettings.clampFontScale(
                prefs[Keys.APP_FONT_SCALE] ?: UserProfileSettings.DEFAULT_APP_FONT_SCALE
            ),
            aiVisionConfig = AiVisionConfig(
                providerId = prefs[Keys.AI_PROVIDER_ID] ?: AiProviderPreset.DEEPSEEK.name,
                baseUrl = prefs[Keys.AI_BASE_URL] ?: AiProviderPreset.DEEPSEEK.defaultBaseUrl,
                apiKey = prefs[Keys.AI_API_KEY] ?: "",
                modelName = prefs[Keys.AI_MODEL_NAME] ?: AiProviderPreset.DEEPSEEK.defaultModel
            )
        )
    }

    suspend fun updateSettings(settings: UserProfileSettings) {
        context.healthPrefsDataStore.edit { prefs ->
            prefs[Keys.NICKNAME] = settings.nickname
            prefs[Keys.GENDER] = settings.gender.name
            prefs[Keys.AGE] = settings.age
            prefs[Keys.HEIGHT_CM] = settings.heightCm
            prefs[Keys.ACTIVITY_LEVEL] = settings.activityLevel.name
            prefs[Keys.GOAL_MODE] = settings.goalMode.name
            prefs[Keys.INITIAL_WEIGHT_KG] = settings.initialWeightKg
            prefs[Keys.TARGET_WEIGHT_KG] = settings.targetWeightKg
            prefs[Keys.GOAL_START_DATE] = settings.goalStartDate

            val t = settings.nutritionTargets
            prefs[Keys.DAILY_CALORIE_BUDGET] = t.dailyCalorieBudget
            prefs[Keys.FAT_MIN] = t.fatRange.minG
            prefs[Keys.FAT_MAX] = t.fatRange.maxG
            prefs[Keys.CARBS_MIN] = t.carbsRange.minG
            prefs[Keys.CARBS_MAX] = t.carbsRange.maxG
            prefs[Keys.PROTEIN_MIN] = t.proteinRange.minG
            prefs[Keys.PROTEIN_MAX] = t.proteinRange.maxG
            prefs[Keys.FIBER_MIN] = t.fiberRange.minG
            prefs[Keys.FIBER_MAX] = t.fiberRange.maxG
            prefs[Keys.MINERALS_MIN] = t.mineralsRange.minG
            prefs[Keys.MINERALS_MAX] = t.mineralsRange.maxG
            prefs[Keys.VITAMINS_MIN] = t.vitaminsRange.minG
            prefs[Keys.VITAMINS_MAX] = t.vitaminsRange.maxG

            prefs[Keys.DAILY_WATER_GOAL_ML] = settings.dailyWaterGoalMl
            prefs[Keys.WATER_CUP_PRESETS] = settings.waterCupPresets.joinToString(",")
            prefs[Keys.INCLUDE_EXERCISE_IN_BUDGET] = settings.includeExerciseInBudget
            prefs[Keys.DEFAULT_FASTING_PLAN] = settings.defaultFastingPlanCode
            prefs[Keys.CUSTOM_FASTING_HOURS] = settings.customFastingHours
            prefs[Keys.FASTING_REMINDER_ENABLED] = settings.fastingReminderEnabled
            prefs[Keys.WATER_REMINDER_ENABLED] = settings.waterReminderEnabled
            prefs[Keys.APP_FONT_SCALE] = UserProfileSettings.clampFontScale(settings.appFontScale)

            prefs[Keys.AI_PROVIDER_ID] = settings.aiVisionConfig.providerId
            prefs[Keys.AI_BASE_URL] = settings.aiVisionConfig.baseUrl
            prefs[Keys.AI_API_KEY] = settings.aiVisionConfig.apiKey
            prefs[Keys.AI_MODEL_NAME] = settings.aiVisionConfig.modelName
        }
    }

    suspend fun updateAiVisionConfig(config: AiVisionConfig) {
        context.healthPrefsDataStore.edit { prefs ->
            prefs[Keys.AI_PROVIDER_ID] = config.providerId
            prefs[Keys.AI_BASE_URL] = config.baseUrl.trim()
            prefs[Keys.AI_API_KEY] = config.apiKey.trim()
            prefs[Keys.AI_MODEL_NAME] = config.modelName.trim()
        }
    }

    suspend fun updateAppFontScale(scale: Float) {
        context.healthPrefsDataStore.edit { prefs ->
            prefs[Keys.APP_FONT_SCALE] = UserProfileSettings.clampFontScale(scale)
        }
    }

    suspend fun updateWeightGoals(initialWeightKg: Float, targetWeightKg: Float, startDate: String) {
        context.healthPrefsDataStore.edit { prefs ->
            prefs[Keys.INITIAL_WEIGHT_KG] = initialWeightKg
            prefs[Keys.TARGET_WEIGHT_KG] = targetWeightKg
            prefs[Keys.GOAL_START_DATE] = startDate
        }
    }

    suspend fun updateFastingPlan(planCode: String, customHours: Int) {
        context.healthPrefsDataStore.edit { prefs ->
            prefs[Keys.DEFAULT_FASTING_PLAN] = planCode
            prefs[Keys.CUSTOM_FASTING_HOURS] = customHours
        }
    }
}
