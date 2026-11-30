package com.ningfive.healthapp.data.repository

import com.ningfive.healthapp.data.local.dao.DailyAmountTuple
import com.ningfive.healthapp.data.local.db.HealthDatabase
import com.ningfive.healthapp.data.local.db.SeedDataProvider
import com.ningfive.healthapp.data.local.entity.BodyRecordEntity
import com.ningfive.healthapp.data.local.entity.ExerciseItemEntity
import com.ningfive.healthapp.data.local.entity.ExerciseLogEntity
import com.ningfive.healthapp.data.local.entity.FastingSessionEntity
import com.ningfive.healthapp.data.local.entity.FastingStatus
import com.ningfive.healthapp.data.local.entity.FoodItemEntity
import com.ningfive.healthapp.data.local.entity.FoodLogEntity
import com.ningfive.healthapp.data.local.entity.MealType
import com.ningfive.healthapp.data.local.entity.WaterLogEntity
import com.ningfive.healthapp.domain.calculator.CalorieCalculator
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

class HealthRepository(
    private val db: HealthDatabase,
    private val catalogProvider: () -> List<FoodItemEntity> = { SeedDataProvider.defaultFoods() }
) {

    private val seedMutex = Mutex()
    @Volatile
    private var seeded = false

    suspend fun ensureSeedData() {
        if (seeded) return
        seedMutex.withLock {
            if (seeded) return
            val catalog = catalogProvider()
            val existingBuiltIn = db.foodDao().getAllBuiltInFoods()
            if (existingBuiltIn.isEmpty()) {
                db.foodDao().insertFoods(catalog)
            } else {
                val existingByKey = existingBuiltIn.associateBy { "${it.name}|${it.brand}" }
                val existingByName = existingBuiltIn.associateBy { it.name }
                val toInsert = mutableListOf<FoodItemEntity>()
                for (item in catalog) {
                    val exact = existingByKey["${item.name}|${item.brand}"]
                    if (exact != null) {
                        if ((exact.aliases.isBlank() && item.aliases.isNotBlank()) ||
                            (exact.ingredientsNote.isBlank() && item.ingredientsNote.isNotBlank())
                        ) {
                            db.foodDao().updateFood(
                                exact.copy(
                                    aliases = exact.aliases.ifBlank { item.aliases },
                                    ingredientsNote = exact.ingredientsNote.ifBlank { item.ingredientsNote }
                                )
                            )
                        }
                    } else {
                        val legacy = existingByName[item.name]
                        if (legacy != null && legacy.brand.isBlank()) {
                            db.foodDao().updateFood(
                                legacy.copy(
                                    category = item.category,
                                    brand = item.brand,
                                    aliases = item.aliases,
                                    ingredientsNote = item.ingredientsNote
                                )
                            )
                        } else {
                            toInsert += item
                        }
                    }
                }
                if (toInsert.isNotEmpty()) {
                    db.foodDao().insertFoods(toInsert)
                }
            }
            if (db.exerciseDao().countExercises() == 0) {
                db.exerciseDao().insertExercises(SeedDataProvider.defaultExercises())
            }
            seeded = true
        }
    }

    suspend fun importCustomFoodPack(items: List<FoodItemEntity>): Int {
        if (items.isEmpty()) return 0
        val existingKeys = (db.foodDao().getAllBuiltInFoods() + db.backupDao().getCustomFoods())
            .map { "${it.name.trim().lowercase()}|${it.brand.trim().lowercase()}" }
            .toHashSet()
        val deduped = mutableListOf<FoodItemEntity>()
        for (item in items) {
            val key = "${item.name.trim().lowercase()}|${item.brand.trim().lowercase()}"
            if (existingKeys.add(key)) {
                deduped += item.copy(id = 0, isCustom = true)
            }
        }
        if (deduped.isNotEmpty()) {
            db.foodDao().insertFoods(deduped)
        }
        return deduped.size
    }

    // --- Foods ---
    fun observeAllFoods(): Flow<List<FoodItemEntity>> = db.foodDao().observeAllFoods()
    fun observeCustomFoods(): Flow<List<FoodItemEntity>> = db.foodDao().observeCustomFoods()
    suspend fun getFoodById(id: Long): FoodItemEntity? = db.foodDao().getFoodById(id)
    suspend fun saveCustomFood(food: FoodItemEntity): Long = db.foodDao().insertFood(food.copy(isCustom = true))
    suspend fun updateFood(food: FoodItemEntity) = db.foodDao().updateFood(food)
    suspend fun deleteFood(food: FoodItemEntity) = db.foodDao().deleteFood(food)
    suspend fun toggleFavoriteFood(id: Long, current: Boolean) = db.foodDao().setFavorite(id, !current)

    // --- Food Logs ---
    fun observeFoodLogsByDate(date: String): Flow<List<FoodLogEntity>> = db.foodDao().observeLogsByDate(date)
    fun observeFoodLogsBetween(startDate: String, endDate: String): Flow<List<FoodLogEntity>> =
        db.foodDao().observeLogsBetween(startDate, endDate)
    fun observeAllFoodLogs(): Flow<List<FoodLogEntity>> = db.foodDao().observeAllLogs()
    fun observeDailyCaloriesBetween(startDate: String, endDate: String): Flow<List<DailyAmountTuple>> =
        db.foodDao().observeDailyCaloriesBetween(startDate, endDate)
    fun observeDistinctFoodDayCount(): Flow<Int> = db.foodDao().observeDistinctLoggedDayCount()

    suspend fun addFoodLogFromItem(
        date: String,
        mealType: MealType,
        food: FoodItemEntity,
        unitName: String,
        amount: Float,
        grams: Float
    ): Long {
        val nutrients = CalorieCalculator.calculateNutrientsForGrams(food, grams)
        val log = FoodLogEntity(
            date = date,
            mealType = mealType.name,
            foodId = food.id,
            foodName = food.name,
            unitName = unitName,
            amount = amount,
            grams = grams,
            calories = nutrients.calories,
            carbs = nutrients.carbs,
            protein = nutrients.protein,
            fat = nutrients.fat,
            fiber = nutrients.fiber,
            minerals = nutrients.minerals,
            vitamins = nutrients.vitamins
        )
        val id = db.foodDao().insertLog(log)
        db.foodDao().incrementUseCount(food.id)
        return id
    }

    suspend fun addManualFoodLog(log: FoodLogEntity): Long = db.foodDao().insertLog(log)
    suspend fun updateFoodLog(log: FoodLogEntity) = db.foodDao().updateLog(log)
    suspend fun deleteFoodLog(id: Long) = db.foodDao().deleteLogById(id)

    suspend fun copyMealToDate(logs: List<FoodLogEntity>, targetDate: String, targetMeal: MealType) {
        val now = System.currentTimeMillis()
        val copied = logs.mapIndexed { idx, it ->
            it.copy(
                id = 0,
                date = targetDate,
                mealType = targetMeal.name,
                createdAt = now + idx
            )
        }
        if (copied.isNotEmpty()) db.foodDao().insertLogs(copied)
    }

    // --- Exercises ---
    fun observeAllExercises(): Flow<List<ExerciseItemEntity>> = db.exerciseDao().observeAllExercises()
    fun observeCustomExercises(): Flow<List<ExerciseItemEntity>> = db.exerciseDao().observeCustomExercises()
    suspend fun saveCustomExercise(item: ExerciseItemEntity): Long =
        db.exerciseDao().insertExercise(item.copy(isCustom = true))
    suspend fun updateExercise(item: ExerciseItemEntity) = db.exerciseDao().updateExercise(item)
    suspend fun deleteExercise(item: ExerciseItemEntity) = db.exerciseDao().deleteExercise(item)

    fun observeExerciseLogsByDate(date: String): Flow<List<ExerciseLogEntity>> =
        db.exerciseDao().observeLogsByDate(date)
    fun observeExerciseLogsBetween(startDate: String, endDate: String): Flow<List<ExerciseLogEntity>> =
        db.exerciseDao().observeLogsBetween(startDate, endDate)
    fun observeAllExerciseLogs(): Flow<List<ExerciseLogEntity>> = db.exerciseDao().observeAllLogs()
    fun observeDailyBurnBetween(startDate: String, endDate: String): Flow<List<DailyAmountTuple>> =
        db.exerciseDao().observeDailyBurnBetween(startDate, endDate)
    fun observeDistinctExerciseDayCount(): Flow<Int> = db.exerciseDao().observeDistinctExerciseDayCount()

    suspend fun addExerciseLog(log: ExerciseLogEntity): Long {
        val id = db.exerciseDao().insertLog(log)
        log.exerciseId?.let { db.exerciseDao().incrementUseCount(it) }
        return id
    }

    suspend fun updateExerciseLog(log: ExerciseLogEntity) = db.exerciseDao().updateLog(log)
    suspend fun deleteExerciseLog(id: Long) = db.exerciseDao().deleteLogById(id)

    // --- Water ---
    fun observeWaterLogsByDate(date: String): Flow<List<WaterLogEntity>> = db.waterDao().observeLogsByDate(date)
    fun observeWaterTotalByDate(date: String): Flow<Int> = db.waterDao().observeTotalMlByDate(date)
    fun observeWaterLogsBetween(startDate: String, endDate: String): Flow<List<WaterLogEntity>> =
        db.waterDao().observeLogsBetween(startDate, endDate)
    fun observeAllWaterLogs(): Flow<List<WaterLogEntity>> = db.waterDao().observeAllLogs()
    suspend fun addWaterLog(date: String, amountMl: Int, drinkType: String): Long =
        db.waterDao().insertLog(WaterLogEntity(date = date, amountMl = amountMl, drinkType = drinkType))
    suspend fun deleteWaterLog(id: Long) = db.waterDao().deleteLogById(id)

    // --- Body Records ---
    fun observeBodyRecordsDesc(): Flow<List<BodyRecordEntity>> = db.bodyRecordDao().observeAllRecordsDesc()
    fun observeBodyRecordsAsc(): Flow<List<BodyRecordEntity>> = db.bodyRecordDao().observeAllRecordsAsc()
    fun observeLatestWeightRecord(): Flow<BodyRecordEntity?> = db.bodyRecordDao().observeLatestWeightRecord()
    fun observeFirstWeightRecord(): Flow<BodyRecordEntity?> = db.bodyRecordDao().observeFirstWeightRecord()
    suspend fun getLatestWeightKgOrDefault(defaultKg: Float): Float =
        db.bodyRecordDao().getLatestWeightRecord()?.weightKg ?: defaultKg
    suspend fun addOrUpdateBodyRecord(record: BodyRecordEntity): Long = db.bodyRecordDao().insertRecord(record)
    suspend fun deleteBodyRecord(id: Long) = db.bodyRecordDao().deleteRecordById(id)

    // --- Fasting ---
    fun observeActiveFasting(): Flow<FastingSessionEntity?> = db.fastingDao().observeActiveSession()
    fun observeAllFastingSessions(): Flow<List<FastingSessionEntity>> = db.fastingDao().observeAllSessionsDesc()

    suspend fun startFasting(planCode: String, targetHours: Int, startMillis: Long): FastingSessionEntity {
        db.fastingDao().getActiveSession()?.let { active ->
            db.fastingDao().updateSession(
                active.copy(status = FastingStatus.CANCELLED.name, endTimeMillis = System.currentTimeMillis())
            )
        }
        val plannedEnd = startMillis + targetHours * 3_600_000L
        val session = FastingSessionEntity(
            planType = planCode,
            targetFastingHours = targetHours,
            startTimeMillis = startMillis,
            plannedEndTimeMillis = plannedEnd,
            status = FastingStatus.ACTIVE.name
        )
        val id = db.fastingDao().insertSession(session)
        return session.copy(id = id)
    }

    suspend fun updateActiveFastingTimes(session: FastingSessionEntity, newStartMillis: Long, newTargetHours: Int): FastingSessionEntity {
        val updated = session.copy(
            targetFastingHours = newTargetHours,
            startTimeMillis = newStartMillis,
            plannedEndTimeMillis = newStartMillis + newTargetHours * 3_600_000L
        )
        db.fastingDao().updateSession(updated)
        return updated
    }

    suspend fun finishFasting(session: FastingSessionEntity, endMillis: Long, completed: Boolean) {
        db.fastingDao().updateSession(
            session.copy(
                endTimeMillis = endMillis,
                status = if (completed) FastingStatus.COMPLETED.name else FastingStatus.CANCELLED.name
            )
        )
    }

    suspend fun deleteFastingSession(id: Long) = db.fastingDao().deleteSessionById(id)
}
