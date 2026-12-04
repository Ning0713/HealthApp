package com.ningfive.healthapp.data.repository

import com.ningfive.healthapp.data.local.dao.DailyAmountTuple
import com.ningfive.healthapp.data.local.db.HealthDatabase
import com.ningfive.healthapp.data.local.db.SeedDataProvider
import com.ningfive.healthapp.data.local.entity.BodyRecordEntity
import com.ningfive.healthapp.data.local.entity.ExerciseCategory
import com.ningfive.healthapp.data.local.entity.ExerciseItemEntity
import com.ningfive.healthapp.data.local.entity.ExerciseLogEntity
import com.ningfive.healthapp.data.local.entity.ExerciseSource
import com.ningfive.healthapp.data.local.entity.FastingSessionEntity
import com.ningfive.healthapp.data.local.entity.FastingStatus
import com.ningfive.healthapp.data.local.entity.FoodCategory
import com.ningfive.healthapp.data.local.entity.FoodItemEntity
import com.ningfive.healthapp.data.local.entity.FoodLogEntity
import com.ningfive.healthapp.data.local.entity.MealType
import com.ningfive.healthapp.data.local.entity.WaterLogEntity
import com.ningfive.healthapp.domain.calculator.CalorieCalculator
import com.ningfive.healthapp.domain.matcher.CatalogMatcher
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlin.math.roundToInt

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
            // Ensure historical food/exercise logs on device are 100% linked to local or custom libraries
            reconcileOrphanLogsWithCatalog()
            seeded = true
        }
    }

    /**
     * Scans all food_logs & exercise_logs and guarantees every record points to an existing
     * local or custom library entry. Unmatched historical entries are automatically archived
     * into the user's custom food/exercise library so no orphan records remain.
     */
    suspend fun reconcileOrphanLogsWithCatalog(defaultWeightKg: Float = 65f): Pair<Int, Int> {
        var fixedFoods = 0
        var fixedExercises = 0

        val allFoods = db.foodDao().getAllFoodsSnapshot().toMutableList()
        val validFoodIds = allFoods.map { it.id }.toHashSet()
        val allFoodLogs = db.foodDao().getAllLogsSnapshot()
        for (log in allFoodLogs) {
            val fid = log.foodId
            if (fid != null && fid > 0L && fid in validFoodIds) continue

            val matched = CatalogMatcher.matchFood(log.foodName, "", allFoods)?.food
            val resolvedFood = matched ?: run {
                val safeGrams = log.grams.coerceAtLeast(1f)
                val factor = 100f / safeGrams
                val unitGrams = if (log.amount > 0f) (safeGrams / log.amount).coerceIn(1f, 3000f) else safeGrams
                val cleanUnit = log.unitName.trim().takeIf { it.isNotBlank() && !it.endsWith("克") } ?: "份"
                val newEntity = FoodItemEntity(
                    name = log.foodName.trim().ifBlank { "历史自定义食物" },
                    category = FoodCategory.HOME_DISH.name,
                    kcalPer100g = round1((log.calories * factor).coerceAtLeast(0f)),
                    carbsPer100g = round1((log.carbs * factor).coerceAtLeast(0f)),
                    proteinPer100g = round1((log.protein * factor).coerceAtLeast(0f)),
                    fatPer100g = round1((log.fat * factor).coerceAtLeast(0f)),
                    fiberPer100g = round1((log.fiber * factor).coerceAtLeast(0f)),
                    mineralsPer100g = round2((log.minerals * factor).coerceAtLeast(0f)),
                    vitaminsPer100g = round2((log.vitamins * factor).coerceAtLeast(0f)),
                    defaultUnitName = cleanUnit,
                    gramsPerUnit = round1(unitGrams),
                    ingredientsNote = "由历史饮食记录自动归入自建食物库",
                    isCustom = true
                )
                val newId = db.foodDao().insertFood(newEntity)
                val saved = newEntity.copy(id = newId)
                allFoods += saved
                validFoodIds += newId
                saved
            }
            db.foodDao().updateLog(log.copy(foodId = resolvedFood.id))
            fixedFoods++
        }

        val allExercises = db.exerciseDao().getAllExercisesSnapshot().toMutableList()
        val validExIds = allExercises.map { it.id }.toHashSet()
        val weightKg = getLatestWeightKgOrDefault(defaultWeightKg).coerceIn(30f, 200f)
        val allExLogs = db.exerciseDao().getAllLogsSnapshot()
        for (log in allExLogs) {
            val eid = log.exerciseId
            if (eid != null && eid > 0L && eid in validExIds) continue

            val matched = CatalogMatcher.matchExercise(log.exerciseName, allExercises)?.exercise
            val resolvedEx = matched ?: run {
                val hours = (log.durationMinutes.coerceAtLeast(1) / 60f)
                val inferredMet = if (log.caloriesBurned > 0f && hours > 0f) {
                    (log.caloriesBurned / (weightKg * hours)).coerceIn(1.5f, 18.0f)
                } else {
                    5.0f
                }
                val newEx = ExerciseItemEntity(
                    name = log.exerciseName.trim().ifBlank { "历史自定义运动" },
                    category = ExerciseCategory.CARDIO.name,
                    metValue = round1(inferredMet),
                    isCustom = true
                )
                val newId = db.exerciseDao().insertExercise(newEx)
                val saved = newEx.copy(id = newId)
                allExercises += saved
                validExIds += newId
                saved
            }
            db.exerciseDao().updateLog(log.copy(exerciseId = resolvedEx.id))
            fixedExercises++
        }

        return fixedFoods to fixedExercises
    }

    private fun round1(v: Float): Float = (v * 10f).roundToInt() / 10f
    private fun round2(v: Float): Float = (v * 100f).roundToInt() / 100f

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
    suspend fun getAllFoodsSnapshot(): List<FoodItemEntity> = db.foodDao().getAllFoodsSnapshot()
    suspend fun getFoodById(id: Long): FoodItemEntity? = db.foodDao().getFoodById(id)
    suspend fun saveCustomFood(food: FoodItemEntity): Long = db.foodDao().insertFood(food.copy(isCustom = true))
    suspend fun saveCustomFoodAndReturn(food: FoodItemEntity): FoodItemEntity {
        val clean = food.copy(id = 0, name = food.name.trim(), brand = food.brand.trim(), isCustom = true)
        val newId = db.foodDao().insertFood(clean)
        return clean.copy(id = newId)
    }
    suspend fun findOrCreateCustomFood(candidate: FoodItemEntity): FoodItemEntity {
        val normName = CatalogMatcher.normalize(candidate.name)
        val normBrand = CatalogMatcher.normalize(candidate.brand)
        val existing = db.foodDao().getAllFoodsSnapshot().firstOrNull {
            CatalogMatcher.normalize(it.name) == normName &&
                CatalogMatcher.normalize(it.brand) == normBrand
        }
        return existing ?: saveCustomFoodAndReturn(candidate)
    }
    suspend fun updateFood(food: FoodItemEntity) = db.foodDao().updateFood(food)
    suspend fun deleteFood(food: FoodItemEntity) = db.foodDao().deleteFood(food)
    suspend fun countFoodLogReferences(foodId: Long): Int = db.foodDao().countLogsByFoodId(foodId)
    suspend fun deleteCustomFoodAndLinkedLogs(food: FoodItemEntity): Int {
        val removedLogs = db.foodDao().countLogsByFoodId(food.id)
        if (removedLogs > 0) {
            db.foodDao().deleteLogsByFoodId(food.id)
        }
        db.foodDao().deleteFood(food)
        return removedLogs
    }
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

    suspend fun addManualFoodLog(log: FoodLogEntity): Long {
        val validFoodId = log.foodId?.takeIf { it > 0L && db.foodDao().getFoodById(it) != null }
            ?: run {
                val allFoods = db.foodDao().getAllFoodsSnapshot()
                val matched = CatalogMatcher.matchFood(log.foodName, "", allFoods)?.food
                if (matched != null) {
                    matched.id
                } else {
                    val safeGrams = log.grams.coerceAtLeast(1f)
                    val factor = 100f / safeGrams
                    saveCustomFood(
                        FoodItemEntity(
                            name = log.foodName.trim().ifBlank { "自定义食物" },
                            category = FoodCategory.HOME_DISH.name,
                            kcalPer100g = round1((log.calories * factor).coerceAtLeast(0f)),
                            carbsPer100g = round1((log.carbs * factor).coerceAtLeast(0f)),
                            proteinPer100g = round1((log.protein * factor).coerceAtLeast(0f)),
                            fatPer100g = round1((log.fat * factor).coerceAtLeast(0f)),
                            fiberPer100g = round1((log.fiber * factor).coerceAtLeast(0f)),
                            mineralsPer100g = round2((log.minerals * factor).coerceAtLeast(0f)),
                            vitaminsPer100g = round2((log.vitamins * factor).coerceAtLeast(0f)),
                            defaultUnitName = log.unitName.trim().ifBlank { "份" },
                            gramsPerUnit = round1(safeGrams),
                            isCustom = true
                        )
                    )
                }
            }
        val id = db.foodDao().insertLog(log.copy(foodId = validFoodId))
        db.foodDao().incrementUseCount(validFoodId)
        return id
    }
    suspend fun updateFoodLog(log: FoodLogEntity) = db.foodDao().updateLog(log)
    suspend fun deleteFoodLog(id: Long) = db.foodDao().deleteLogById(id)

    suspend fun copyMealToDate(logs: List<FoodLogEntity>, targetDate: String, targetMeal: MealType) {
        if (logs.isEmpty()) return
        val now = System.currentTimeMillis()
        val allFoods = db.foodDao().getAllFoodsSnapshot()
        val validIds = allFoods.map { it.id }.toHashSet()
        val copied = logs.mapIndexedNotNull { idx, it ->
            val resolvedId = it.foodId?.takeIf { fid -> fid > 0L && fid in validIds }
                ?: CatalogMatcher.matchFood(it.foodName, "", allFoods)?.food?.id
                ?: return@mapIndexedNotNull null
            it.copy(
                id = 0,
                date = targetDate,
                mealType = targetMeal.name,
                foodId = resolvedId,
                createdAt = now + idx
            )
        }
        if (copied.isNotEmpty()) db.foodDao().insertLogs(copied)
    }

    // --- Exercises ---
    fun observeAllExercises(): Flow<List<ExerciseItemEntity>> = db.exerciseDao().observeAllExercises()
    fun observeCustomExercises(): Flow<List<ExerciseItemEntity>> = db.exerciseDao().observeCustomExercises()
    suspend fun getAllExercisesSnapshot(): List<ExerciseItemEntity> = db.exerciseDao().getAllExercisesSnapshot()
    suspend fun getExerciseById(id: Long): ExerciseItemEntity? = db.exerciseDao().getExerciseById(id)
    suspend fun saveCustomExercise(item: ExerciseItemEntity): Long =
        db.exerciseDao().insertExercise(item.copy(isCustom = true))
    suspend fun saveCustomExerciseAndReturn(item: ExerciseItemEntity): ExerciseItemEntity {
        val clean = item.copy(
            id = 0,
            name = item.name.trim(),
            metValue = item.metValue.coerceIn(1f, 25f),
            isCustom = true
        )
        val newId = db.exerciseDao().insertExercise(clean)
        return clean.copy(id = newId)
    }
    suspend fun findOrCreateCustomExercise(candidate: ExerciseItemEntity): ExerciseItemEntity {
        val normName = CatalogMatcher.normalize(candidate.name)
        val existing = db.exerciseDao().getAllExercisesSnapshot().firstOrNull {
            CatalogMatcher.normalize(it.name) == normName
        }
        return existing ?: saveCustomExerciseAndReturn(candidate)
    }
    suspend fun updateExercise(item: ExerciseItemEntity) = db.exerciseDao().updateExercise(item)
    suspend fun deleteExercise(item: ExerciseItemEntity) = db.exerciseDao().deleteExercise(item)
    suspend fun countExerciseLogReferences(exerciseId: Long): Int =
        db.exerciseDao().countLogsByExerciseId(exerciseId)
    suspend fun deleteCustomExerciseAndLinkedLogs(item: ExerciseItemEntity): Int {
        val removedLogs = db.exerciseDao().countLogsByExerciseId(item.id)
        if (removedLogs > 0) {
            db.exerciseDao().deleteLogsByExerciseId(item.id)
        }
        db.exerciseDao().deleteExercise(item)
        return removedLogs
    }

    fun observeExerciseLogsByDate(date: String): Flow<List<ExerciseLogEntity>> =
        db.exerciseDao().observeLogsByDate(date)
    fun observeExerciseLogsBetween(startDate: String, endDate: String): Flow<List<ExerciseLogEntity>> =
        db.exerciseDao().observeLogsBetween(startDate, endDate)
    fun observeAllExerciseLogs(): Flow<List<ExerciseLogEntity>> = db.exerciseDao().observeAllLogs()
    fun observeDailyBurnBetween(startDate: String, endDate: String): Flow<List<DailyAmountTuple>> =
        db.exerciseDao().observeDailyBurnBetween(startDate, endDate)
    fun observeDistinctExerciseDayCount(): Flow<Int> = db.exerciseDao().observeDistinctExerciseDayCount()

    suspend fun addExerciseLogFromItem(
        date: String,
        exercise: ExerciseItemEntity,
        durationMinutes: Int,
        caloriesBurned: Float,
        note: String = "",
        source: String = ExerciseSource.MANUAL
    ): Long {
        require(exercise.id > 0L) { "运动条目尚未入库，无法记录" }
        val log = ExerciseLogEntity(
            date = date,
            exerciseId = exercise.id,
            exerciseName = exercise.name,
            durationMinutes = durationMinutes.coerceAtLeast(1),
            caloriesBurned = caloriesBurned.coerceAtLeast(0f),
            externalSource = source,
            note = note.trim()
        )
        val id = db.exerciseDao().insertLog(log)
        db.exerciseDao().incrementUseCount(exercise.id)
        return id
    }

    suspend fun addExerciseLog(log: ExerciseLogEntity): Long {
        val validExId = log.exerciseId?.takeIf { it > 0L && db.exerciseDao().getExerciseById(it) != null }
            ?: run {
                val allEx = db.exerciseDao().getAllExercisesSnapshot()
                val matched = CatalogMatcher.matchExercise(log.exerciseName, allEx)?.exercise
                matched?.id ?: saveCustomExercise(
                    ExerciseItemEntity(
                        name = log.exerciseName.trim().ifBlank { "自定义运动" },
                        category = ExerciseCategory.CARDIO.name,
                        metValue = 5.0f,
                        isCustom = true
                    )
                )
            }
        val id = db.exerciseDao().insertLog(log.copy(exerciseId = validExId))
        db.exerciseDao().incrementUseCount(validExId)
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
