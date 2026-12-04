package com.ningfive.healthapp.ui.screen.diary

import com.ningfive.healthapp.ui.theme.AppIcons
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.ningfive.healthapp.data.ai.AiScanMode
import com.ningfive.healthapp.data.local.entity.ExerciseLogEntity
import com.ningfive.healthapp.data.local.entity.ExerciseSource
import com.ningfive.healthapp.data.local.entity.FoodItemEntity
import com.ningfive.healthapp.data.local.entity.FoodLogEntity
import com.ningfive.healthapp.data.local.entity.MealType
import com.ningfive.healthapp.data.share.DailyShareSnapshot
import com.ningfive.healthapp.di.AppContainer
import com.ningfive.healthapp.domain.model.NutritionDimension
import com.ningfive.healthapp.ui.components.ConfirmNewExercisesToLibraryDialog
import com.ningfive.healthapp.ui.components.DailySharePosterSheet
import com.ningfive.healthapp.ui.components.FoodPortionSheet
import com.ningfive.healthapp.ui.components.NewExerciseLibraryDraft
import com.ningfive.healthapp.ui.components.WeeklyCalorieHeader
import com.ningfive.healthapp.ui.screen.ai.AiVisionSheet
import com.ningfive.healthapp.ui.screen.ai.AiVisionViewModel
import com.ningfive.healthapp.ui.theme.FormatUtils
import com.ningfive.healthapp.ui.theme.HealthCard
import com.ningfive.healthapp.ui.theme.HealthColors
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlin.math.roundToInt

@Composable
fun DiaryScreen(
    viewModel: DiaryViewModel,
    aiVisionViewModel: AiVisionViewModel,
    container: AppContainer,
    onNavigateToFasting: () -> Unit,
    onNavigateToHealthSync: () -> Unit,
    onNavigateToAiConfig: () -> Unit
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val snackbarHostState = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()

    var showFoodPickerForMeal by remember { mutableStateOf<MealType?>(null) }
    var editingLogPair by remember { mutableStateOf<Pair<FoodLogEntity, FoodItemEntity>?>(null) }
    var showExercisePicker by remember { mutableStateOf(false) }
    var showWaterSheet by remember { mutableStateOf(false) }
    var showNutritionDetail by remember { mutableStateOf(false) }
    var showSharePoster by remember { mutableStateOf(false) }
    var showQuickAddMenu by remember { mutableStateOf(false) }
    var aiSheetRequest by remember { mutableStateOf<Pair<AiScanMode, MealType>?>(null) }

    val importWorkoutFileLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        scope.launch {
            val text = withContext(Dispatchers.IO) {
                context.contentResolver.openInputStream(uri)?.bufferedReader()?.use { it.readText() }
            }
            if (!text.isNullOrBlank()) {
                viewModel.importWorkoutXml(text)
            }
        }
    }

    LaunchedEffect(state.syncMessage) {
        val msg = state.syncMessage ?: return@LaunchedEffect
        snackbarHostState.showSnackbar(msg)
        viewModel.clearSyncMessage()
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(HealthColors.PageBg)
    ) {
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(bottom = 104.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item(key = "header") {
                WeeklyCalorieHeader(
                    selectedDate = state.selectedDate,
                    weekDays = state.weekDays,
                    dailyBudget = state.settings.nutritionTargets.dailyCalorieBudget,
                    onSelectDate = viewModel::selectDate,
                    onShiftWeek = viewModel::shiftWeek,
                    onJumpToday = viewModel::jumpToday,
                    onShareDaily = { showSharePoster = true }
                )
            }

            // Active fasting subtle banner if running
            if (state.activeFasting != null) {
                item(key = "fasting_banner") {
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = HealthColors.SoftGreenBg,
                        border = BorderStroke(1.dp, HealthColors.PrimaryGreen.copy(alpha = 0.25f)),
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp)
                            .clip(RoundedCornerShape(16.dp))
                            .clickable { onNavigateToFasting() }
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(
                                    AppIcons.Timer,
                                    contentDescription = null,
                                    tint = HealthColors.PrimaryGreen,
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(Modifier.width(8.dp))
                                Text(
                                    text = "正在进行 ${state.activeFasting!!.planType} 轻断食中",
                                    fontSize = 13.sp,
                                    fontWeight = FontWeight.Medium,
                                    color = HealthColors.PrimaryGreenDeep
                                )
                            }
                            Text(
                                text = "查看计时 >",
                                fontSize = 12.sp,
                                color = HealthColors.PrimaryGreen
                            )
                        }
                    }
                }
            }

            // Dual horizontally scrollable ShiKaKa summary cards: Nutrition + Calorie Budget
            item(key = "summary_carousel") {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState())
                        .padding(horizontal = 16.dp),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    // Card 1: Macro Bars + 6-Dimension Structure Entry
                    MacroSummaryCard(
                        state = state,
                        onOpenSixDimDetail = { showNutritionDetail = true },
                        modifier = Modifier.width(260.dp)
                    )
                    // Card 2: Calorie Budget Card (还可以吃 / 净热量 / 已摄入 / 运动消耗)
                    CalorieBudgetCard(
                        state = state,
                        modifier = Modifier.width(230.dp)
                    )
                }
            }

            // Independent Water Tracking Strip (matches ShiKaKa layout)
            item(key = "water_strip") {
                WaterQuickStripCard(
                    currentMl = state.waterTotalMl,
                    goalMl = state.settings.dailyWaterGoalMl,
                    onClick = { showWaterSheet = true },
                    modifier = Modifier.padding(horizontal = 16.dp)
                )
            }

            // Meal Cards (only show populated meals; if none logged, show friendly empty card + 4 quick meal buttons)
            val groupedMeals = state.foodLogs.groupBy { MealType.fromName(it.mealType) }
            if (state.foodLogs.isEmpty()) {
                item(key = "empty_meals") {
                    EmptyMealsCard(
                        onPickMeal = { showFoodPickerForMeal = it },
                        onOpenAiScan = {
                            aiSheetRequest = AiScanMode.MEAL_CALORIE to defaultMealForCurrentHour()
                        },
                        modifier = Modifier.padding(horizontal = 16.dp)
                    )
                }
            } else {
                MealType.entries.forEach { meal ->
                    val logs = groupedMeals[meal].orEmpty()
                    if (logs.isNotEmpty()) {
                        item(key = "meal_${meal.name}") {
                            MealSectionCard(
                                mealType = meal,
                                logs = logs,
                                onAddFood = { showFoodPickerForMeal = meal },
                                onCopyToToday = { viewModel.copyMealToToday(logs, meal) },
                                onOpenNutrition = { showNutritionDetail = true },
                                onEditLog = { log ->
                                    scope.launch {
                                        val food = viewModel.findFoodForLog(log)
                                        editingLogPair = log to food
                                    }
                                },
                                onDeleteLog = viewModel::deleteFoodLog,
                                modifier = Modifier.padding(horizontal = 16.dp)
                            )
                        }
                    }
                }
                // Quick add other meal chips
                val missingMeals = MealType.entries.filter { groupedMeals[it].isNullOrEmpty() }
                if (missingMeals.isNotEmpty()) {
                    item(key = "quick_missing_meals") {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            missingMeals.forEach { meal ->
                                Surface(
                                    shape = RoundedCornerShape(14.dp),
                                    color = Color.White,
                                    border = BorderStroke(1.dp, HealthColors.CardBorder),
                                    modifier = Modifier
                                        .weight(1f)
                                        .clip(RoundedCornerShape(14.dp))
                                        .clickable { showFoodPickerForMeal = meal }
                                ) {
                                    Text(
                                        text = "+ ${meal.label}",
                                        fontSize = 13.sp,
                                        color = HealthColors.PrimaryGreenDeep,
                                        fontWeight = FontWeight.Medium,
                                        modifier = Modifier.padding(vertical = 10.dp),
                                        textAlign = androidx.compose.ui.text.style.TextAlign.Center
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // Exercise Burn Card with .tcx / .gpx Workout File Import
            item(key = "exercise_section") {
                ExerciseSectionCard(
                    logs = state.exerciseLogs,
                    totalBurnedKcal = state.totalBurnedKcal,
                    onAddExercise = { showExercisePicker = true },
                    onImportWorkoutFile = { importWorkoutFileLauncher.launch(arrayOf("*/*")) },
                    onDeleteLog = viewModel::deleteExerciseLog,
                    modifier = Modifier.padding(horizontal = 16.dp)
                )
            }
        }

        // Floating Dual Action Capsule: AI Camera Scan + Quick Add Menu (Bottom Right, ShiKaKa style)
        Column(
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .padding(end = 18.dp, bottom = 18.dp),
            horizontalAlignment = Alignment.End,
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            if (showQuickAddMenu) {
                QuickAddActionChip("记饮食热量", AppIcons.Restaurant, HealthColors.PrimaryGreen) {
                    showQuickAddMenu = false
                    showFoodPickerForMeal = defaultMealForCurrentHour()
                }
                QuickAddActionChip("记运动消耗", AppIcons.DirectionsRun, HealthColors.ExerciseBlue) {
                    showQuickAddMenu = false
                    showExercisePicker = true
                }
                QuickAddActionChip("记喝水量", AppIcons.LocalDrink, HealthColors.WaterBlue) {
                    showQuickAddMenu = false
                    showWaterSheet = true
                }
            }
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Surface(
                    shape = RoundedCornerShape(28.dp),
                    color = Color.White,
                    border = BorderStroke(1.2.dp, HealthColors.PrimaryGreen.copy(alpha = 0.45f)),
                    shadowElevation = 4.dp,
                    modifier = Modifier
                        .height(52.dp)
                        .clip(RoundedCornerShape(28.dp))
                        .clickable {
                            showQuickAddMenu = false
                            aiSheetRequest = AiScanMode.MEAL_CALORIE to defaultMealForCurrentHour()
                        }
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 16.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = AppIcons.PhotoCamera,
                            contentDescription = "AI拍照识图",
                            tint = HealthColors.PrimaryGreenDeep,
                            modifier = Modifier.size(20.dp)
                        )
                        Spacer(Modifier.width(6.dp))
                        Text(
                            text = "AI 识图",
                            fontSize = 14.sp,
                            fontWeight = FontWeight.Bold,
                            color = HealthColors.PrimaryGreenDeep
                        )
                    }
                }
                FloatingActionButton(
                    onClick = { showQuickAddMenu = !showQuickAddMenu },
                    shape = CircleShape,
                    containerColor = HealthColors.PrimaryGreen,
                    contentColor = Color.White
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Add,
                        contentDescription = "快速记录",
                        modifier = Modifier.size(28.dp)
                    )
                }
            }
        }

        SnackbarHost(
            hostState = snackbarHostState,
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .padding(bottom = 84.dp)
        )
    }

    // --- Modals & Sheets ---
    showFoodPickerForMeal?.let { targetMeal ->
        FoodPickerSheet(
            foods = state.allFoods,
            selectedDate = state.selectedDate,
            mealType = targetMeal,
            aiConfig = state.settings.aiVisionConfig,
            onAnalyzeFoodByText = viewModel::analyzeFoodByText,
            onOpenAiSettings = {
                showFoodPickerForMeal = null
                onNavigateToAiConfig()
            },
            onOpenAiLabelScan = {
                showFoodPickerForMeal = null
                aiSheetRequest = AiScanMode.NUTRITION_LABEL to targetMeal
            },
            onToggleFavorite = viewModel::toggleFavoriteFood,
            onAddFromCatalog = { date, meal, food, unit, amt, grams ->
                viewModel.addFoodFromCatalog(date, meal, food, unit, amt, grams)
                showFoodPickerForMeal = null
            },
            onAddQuickCustomAndLog = { date, meal, customFood, grams ->
                viewModel.confirmQuickCustomFoodAndLog(date, meal, customFood, grams)
                showFoodPickerForMeal = null
            },
            onSaveCustomFood = { item ->
                viewModel.saveCustomFoodEntityAndReturn(item)
            },
            onDismiss = { showFoodPickerForMeal = null }
        )
    }

    aiSheetRequest?.let { (mode, meal) ->
        AiVisionSheet(
            viewModel = aiVisionViewModel,
            initialMode = mode,
            targetDate = state.selectedDate,
            targetMealType = meal,
            onOpenAiSettings = onNavigateToAiConfig,
            onCompletedMessage = viewModel::showMessage,
            onDismiss = { aiSheetRequest = null }
        )
    }

    editingLogPair?.let { (log, food) ->
        val liveFood = state.allFoods.firstOrNull { it.id == food.id } ?: food
        FoodPortionSheet(
            food = liveFood,
            initialDate = state.selectedDate,
            initialMealType = MealType.fromName(log.mealType),
            initialUnitName = log.unitName,
            initialAmount = log.amount,
            confirmButtonText = "保存修改",
            onToggleFavorite = { if (liveFood.id > 0) viewModel.toggleFavoriteFood(liveFood) },
            onDismiss = { editingLogPair = null },
            onConfirm = { date, meal, unit, amt, grams ->
                viewModel.updateFoodLogPortion(log, liveFood, date, meal, unit, amt, grams)
                editingLogPair = null
            }
        )
    }

    if (showExercisePicker) {
        ExercisePickerSheet(
            exercises = state.allExercises,
            weightKg = state.latestWeightKg,
            aiConfig = state.settings.aiVisionConfig,
            onAnalyzeExerciseByText = viewModel::analyzeExerciseByText,
            onOpenAiSettings = {
                showExercisePicker = false
                onNavigateToAiConfig()
            },
            onOpenAiWorkoutScan = {
                showExercisePicker = false
                aiSheetRequest = AiScanMode.WORKOUT_CAPTURE to defaultMealForCurrentHour()
            },
            onDismiss = { showExercisePicker = false },
            onConfirm = { item, minutes, kcal, note ->
                viewModel.addExerciseLog(state.selectedDate, item, minutes, kcal, note)
                showExercisePicker = false
            },
            onSaveCustomExercise = { item ->
                viewModel.saveCustomExerciseEntityAndReturn(item)
            }
        )
    }

    state.pendingWorkoutImport?.let { prepared ->
        ConfirmNewExercisesToLibraryDialog(
            drafts = prepared.unmatchedDrafts.map { draft ->
                NewExerciseLibraryDraft(
                    key = draft.sourceSportName,
                    name = draft.name,
                    category = draft.category,
                    metValue = draft.metValue,
                    contextHint = "共 ${draft.recordCount} 条记录"
                )
            },
            allExercises = state.allExercises,
            title = "导入运动前确认归入自建运动库",
            subtitle = "导入文件中包含 ${prepared.unmatchedDrafts.size} 种本地/自建运动库未收录的运动。请确认并可自行调节名称、分类与 MET，归入「自建运动库」后再导入运动列表。",
            confirmButtonText = "确认入库并导入运动",
            onDismiss = viewModel::dismissPendingWorkoutImport,
            onConfirm = viewModel::confirmPendingWorkoutImport
        )
    }

    if (showWaterSheet) {
        WaterLogSheet(
            currentMl = state.waterTotalMl,
            goalMl = state.settings.dailyWaterGoalMl,
            cupPresets = state.settings.waterCupPresets,
            logs = state.waterLogs,
            onAddWater = viewModel::addWater,
            onDeleteWater = viewModel::deleteWater,
            onDismiss = { showWaterSheet = false }
        )
    }

    if (showNutritionDetail) {
        NutritionDetailSheet(
            dateLabel = state.selectedDate.toString(),
            totalCalories = state.nutritionTotals.calories,
            breakdown = state.nutritionBreakdown,
            onDismiss = { showNutritionDetail = false }
        )
    }

    if (showSharePoster) {
        DailySharePosterSheet(
            snapshot = DailyShareSnapshot(
                date = state.selectedDate,
                nickname = state.settings.nickname,
                dailyBudgetKcal = state.settings.nutritionTargets.dailyCalorieBudget,
                intakeKcal = state.nutritionTotals.calories,
                burnedKcal = state.totalBurnedKcal,
                remainingKcal = state.remainingKcal,
                netKcal = state.netKcal,
                waterTotalMl = state.waterTotalMl,
                waterGoalMl = state.settings.dailyWaterGoalMl,
                activeFastingPlan = state.activeFasting?.planType,
                breakdown = state.nutritionBreakdown,
                foodLogs = state.foodLogs,
                exerciseLogs = state.exerciseLogs
            ),
            onResultMessage = viewModel::showMessage,
            onDismiss = { showSharePoster = false }
        )
    }
}

@Composable
private fun MacroSummaryCard(
    state: DiaryUiState,
    onOpenSixDimDetail: () -> Unit,
    modifier: Modifier = Modifier
) {
    val t = state.settings.nutritionTargets
    val n = state.nutritionTotals
    HealthCard(modifier = modifier, contentPadding = 14.dp) {
        MacroMiniBar(
            label = "碳水",
            actualG = n.carbs,
            targetMaxG = t.carbsRange.maxG,
            color = HealthColors.NutriCarbSky
        )
        Spacer(Modifier.height(8.dp))
        MacroMiniBar(
            label = "蛋白",
            actualG = n.protein,
            targetMaxG = t.proteinRange.maxG,
            color = HealthColors.NutriProteinIndigo
        )
        Spacer(Modifier.height(8.dp))
        MacroMiniBar(
            label = "脂肪",
            actualG = n.fat,
            targetMaxG = t.fatRange.maxG,
            color = HealthColors.StatusOrange
        )
        Spacer(Modifier.height(10.dp))
        // Entry to Mi Fitness-style 6-dimension breakdown
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(18.dp))
                .background(
                    Brush.horizontalGradient(
                        listOf(Color(0xFFE7F7EA), Color(0xFFF6FBE4))
                    )
                )
                .clickable { onOpenSixDimDetail() }
                .padding(vertical = 8.dp),
            contentAlignment = Alignment.Center
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    AppIcons.PieChart,
                    contentDescription = null,
                    tint = HealthColors.PrimaryGreenDeep,
                    modifier = Modifier.size(16.dp)
                )
                Spacer(Modifier.width(6.dp))
                Text(
                    text = "6维营养结构（纤维/矿物质/维生素）",
                    fontSize = 12.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = HealthColors.PrimaryGreenDeep
                )
            }
        }
    }
}

@Composable
private fun MacroMiniBar(
    label: String,
    actualG: Float,
    targetMaxG: Float,
    color: Color
) {
    val ratio = if (targetMaxG > 0f) (actualG / targetMaxG) else 0f
    val pct = (ratio * 100f).roundToInt()
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = "$label ${FormatUtils.fmt1(actualG)}g",
            fontSize = 12.sp,
            fontWeight = FontWeight.Medium,
            color = color,
            modifier = Modifier.width(78.dp),
            maxLines = 1
        )
        LinearProgressIndicator(
            progress = { ratio.coerceIn(0f, 1f) },
            modifier = Modifier
                .weight(1f)
                .height(6.dp)
                .clip(RoundedCornerShape(3.dp)),
            color = color,
            trackColor = HealthColors.SegmentedBg
        )
        Spacer(Modifier.width(6.dp))
        Text(
            text = "$pct% ${FormatUtils.fmt1(targetMaxG)}",
            fontSize = 11.sp,
            color = HealthColors.TextSecondary,
            modifier = Modifier.width(64.dp),
            textAlign = androidx.compose.ui.text.style.TextAlign.End,
            maxLines = 1
        )
    }
}

@Composable
private fun CalorieBudgetCard(
    state: DiaryUiState,
    modifier: Modifier = Modifier
) {
    val isOver = state.remainingKcal < 0f
    val budget = state.settings.nutritionTargets.dailyCalorieBudget
    val effectiveBudget = budget + if (state.settings.includeExerciseInBudget) state.totalBurnedKcal else 0f
    val progress = if (effectiveBudget > 0f) (state.nutritionTotals.calories / effectiveBudget).coerceIn(0f, 1f) else 0f

    HealthCard(modifier = modifier, contentPadding = 14.dp) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.weight(1f)) {
                Box(
                    modifier = Modifier
                        .size(34.dp)
                        .clip(CircleShape)
                        .background(HealthColors.SoftGreenBg),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        AppIcons.Restaurant,
                        contentDescription = null,
                        tint = HealthColors.PrimaryGreen,
                        modifier = Modifier.size(18.dp)
                    )
                }
                Spacer(Modifier.height(6.dp))
                Text(
                    text = if (isOver) "已超标" else "还可以吃",
                    fontSize = 11.sp,
                    color = HealthColors.TextSecondary
                )
                Text(
                    text = kotlin.math.abs(state.remainingKcal).roundToInt().toString(),
                    fontSize = 24.sp,
                    fontWeight = FontWeight.Bold,
                    color = if (isOver) HealthColors.StatusRed else HealthColors.PrimaryGreen
                )
            }
            Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.weight(1f)) {
                Box(
                    modifier = Modifier
                        .size(34.dp)
                        .clip(CircleShape)
                        .background(HealthColors.SoftGreenBg),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        AppIcons.LocalFireDepartment,
                        contentDescription = null,
                        tint = HealthColors.PrimaryGreen,
                        modifier = Modifier.size(18.dp)
                    )
                }
                Spacer(Modifier.height(6.dp))
                Text("净热量", fontSize = 11.sp, color = HealthColors.TextSecondary)
                Text(
                    text = state.netKcal.roundToInt().toString(),
                    fontSize = 24.sp,
                    fontWeight = FontWeight.Bold,
                    color = HealthColors.PrimaryGreenDeep
                )
            }
        }
        Spacer(Modifier.height(10.dp))
        LinearProgressIndicator(
            progress = { progress },
            modifier = Modifier
                .fillMaxWidth()
                .height(6.dp)
                .clip(RoundedCornerShape(3.dp)),
            color = if (isOver) HealthColors.StatusRed else HealthColors.PrimaryGreen,
            trackColor = HealthColors.SegmentedBg
        )
        Spacer(Modifier.height(6.dp))
        Text(
            text = "摄入 ${state.nutritionTotals.calories.roundToInt()} · 运动 ${state.totalBurnedKcal.roundToInt()} · 预算 $budget",
            fontSize = 10.sp,
            color = HealthColors.TextMuted,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
private fun WaterQuickStripCard(
    currentMl: Int,
    goalMl: Int,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val progress = if (goalMl > 0) (currentMl.toFloat() / goalMl.toFloat()).coerceIn(0f, 1f) else 0f
    Surface(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(20.dp))
            .clickable { onClick() },
        shape = RoundedCornerShape(20.dp),
        color = Color.White,
        border = BorderStroke(1.dp, HealthColors.CardBorder)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.weight(1f)
            ) {
                Icon(
                    AppIcons.LocalDrink,
                    contentDescription = null,
                    tint = HealthColors.WaterBlue,
                    modifier = Modifier.size(24.dp)
                )
                Spacer(Modifier.width(10.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Row(verticalAlignment = Alignment.Bottom) {
                        Text(
                            text = "喝水记录",
                            fontSize = 15.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = HealthColors.WaterBlue
                        )
                        Spacer(Modifier.width(10.dp))
                        Text(
                            text = "$currentMl / $goalMl ml",
                            fontSize = 13.sp,
                            color = HealthColors.TextSecondary
                        )
                    }
                    Spacer(Modifier.height(6.dp))
                    LinearProgressIndicator(
                        progress = { progress },
                        modifier = Modifier
                            .fillMaxWidth(0.88f)
                            .height(5.dp)
                            .clip(RoundedCornerShape(3.dp)),
                        color = HealthColors.WaterBlue,
                        trackColor = HealthColors.WaterSoftBg
                    )
                }
            }
            Box(
                modifier = Modifier
                    .size(34.dp)
                    .clip(CircleShape)
                    .background(HealthColors.WaterBlue),
                contentAlignment = Alignment.Center
            ) {
                Icon(Icons.Rounded.Add, contentDescription = "记喝水", tint = Color.White, modifier = Modifier.size(20.dp))
            }
        }
    }
}

@Composable
private fun EmptyMealsCard(
    onPickMeal: (MealType) -> Unit,
    onOpenAiScan: () -> Unit,
    modifier: Modifier = Modifier
) {
    HealthCard(modifier = modifier) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 10.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Box(
                modifier = Modifier
                    .size(56.dp)
                    .clip(CircleShape)
                    .background(HealthColors.SoftGreenBg),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    AppIcons.Restaurant,
                    contentDescription = null,
                    tint = HealthColors.PrimaryGreen,
                    modifier = Modifier.size(28.dp)
                )
            }
            Spacer(Modifier.height(10.dp))
            Text("今日尚未记录饮食", fontSize = 15.sp, fontWeight = FontWeight.SemiBold, color = HealthColors.TextPrimary)
            Spacer(Modifier.height(4.dp))
            Text("选择餐次搜索 1000+ 食物库，或直接 AI 拍照识别", fontSize = 12.sp, color = HealthColors.TextMuted)
            Spacer(Modifier.height(14.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                MealType.entries.forEach { meal ->
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = HealthColors.SoftGreenBg,
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(14.dp))
                            .clickable { onPickMeal(meal) }
                    ) {
                        Text(
                            text = meal.label,
                            fontSize = 13.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = HealthColors.PrimaryGreenDeep,
                            modifier = Modifier.padding(vertical = 10.dp),
                            textAlign = androidx.compose.ui.text.style.TextAlign.Center
                        )
                    }
                }
            }
            Spacer(Modifier.height(10.dp))
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = Color.White,
                border = BorderStroke(1.dp, HealthColors.PrimaryGreen.copy(alpha = 0.4f)),
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(14.dp))
                    .clickable { onOpenAiScan() }
            ) {
                Row(
                    modifier = Modifier.padding(vertical = 9.dp),
                    horizontalArrangement = Arrangement.Center,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        AppIcons.PhotoCamera,
                        contentDescription = null,
                        tint = HealthColors.PrimaryGreenDeep,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(Modifier.width(6.dp))
                    Text(
                        text = "AI 拍照识热量 / 成分表 / 配料表",
                        fontSize = 13.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = HealthColors.PrimaryGreenDeep
                    )
                }
            }
        }
    }
}

@Composable
private fun MealSectionCard(
    mealType: MealType,
    logs: List<FoodLogEntity>,
    onAddFood: () -> Unit,
    onCopyToToday: () -> Unit,
    onOpenNutrition: () -> Unit,
    onEditLog: (FoodLogEntity) -> Unit,
    onDeleteLog: (Long) -> Unit,
    modifier: Modifier = Modifier
) {
    val mealTotalKcal = logs.sumOf { it.calories.toDouble() }.toFloat()

    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(20.dp),
        color = Color.White,
        border = BorderStroke(1.dp, HealthColors.CardBorder)
    ) {
        Column {
            // Soft mint-green meal header strip (matches ShiKaKa s_day25.png)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(HealthColors.SoftGreenBg)
                    .padding(horizontal = 14.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        AppIcons.Restaurant,
                        contentDescription = null,
                        tint = HealthColors.PrimaryGreenDeep,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(Modifier.width(6.dp))
                    Text(
                        text = mealType.label,
                        fontSize = 15.sp,
                        fontWeight = FontWeight.Bold,
                        color = HealthColors.PrimaryGreenDeep
                    )
                    Spacer(Modifier.width(10.dp))
                    Text(
                        text = "${FormatUtils.fmt1(mealTotalKcal)}千卡",
                        fontSize = 13.sp,
                        color = HealthColors.PrimaryGreen
                    )
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconButton(onClick = onOpenNutrition, modifier = Modifier.size(30.dp)) {
                        Icon(AppIcons.PieChart, contentDescription = "营养结构", tint = HealthColors.PrimaryGreenDeep, modifier = Modifier.size(18.dp))
                    }
                    IconButton(onClick = onCopyToToday, modifier = Modifier.size(30.dp)) {
                        Icon(AppIcons.ContentCopy, contentDescription = "复制到今天", tint = HealthColors.PrimaryGreenDeep, modifier = Modifier.size(17.dp))
                    }
                    IconButton(onClick = onAddFood, modifier = Modifier.size(30.dp)) {
                        Icon(Icons.Rounded.Add, contentDescription = "添加食物", tint = HealthColors.PrimaryGreenDeep, modifier = Modifier.size(20.dp))
                    }
                }
            }

            // Food items
            logs.forEachIndexed { idx, log ->
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { onEditLog(log) }
                        .padding(horizontal = 16.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = log.foodName,
                            fontSize = 15.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = HealthColors.TextPrimary
                        )
                        Spacer(Modifier.height(3.dp))
                        val portionDesc = if (log.unitName == "克") {
                            "${FormatUtils.fmt1(log.grams)}克"
                        } else {
                            "${FormatUtils.fmt1(log.amount)}${log.unitName} (${FormatUtils.fmt1(log.grams)}克)"
                        }
                        Text(
                            text = portionDesc,
                            fontSize = 12.sp,
                            color = HealthColors.TextSecondary
                        )
                    }
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Column(horizontalAlignment = Alignment.End) {
                            Text(
                                text = FormatUtils.fmt1(log.calories),
                                fontSize = 16.sp,
                                fontWeight = FontWeight.Bold,
                                color = HealthColors.PrimaryGreen
                            )
                            Text(
                                text = "+千卡",
                                fontSize = 10.sp,
                                color = HealthColors.PrimaryGreen.copy(alpha = 0.8f)
                            )
                        }
                        Spacer(Modifier.width(6.dp))
                        IconButton(onClick = { onDeleteLog(log.id) }, modifier = Modifier.size(28.dp)) {
                            Icon(
                                AppIcons.DeleteOutline,
                                contentDescription = "删除",
                                tint = HealthColors.TextMuted,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }
                }
                if (idx < logs.lastIndex) {
                    HorizontalDivider(color = HealthColors.SubtleDivider, modifier = Modifier.padding(horizontal = 16.dp))
                }
            }
        }
    }
}

@Composable
private fun ExerciseSectionCard(
    logs: List<ExerciseLogEntity>,
    totalBurnedKcal: Float,
    onAddExercise: () -> Unit,
    onImportWorkoutFile: () -> Unit,
    onDeleteLog: (Long) -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(20.dp),
        color = Color.White,
        border = BorderStroke(1.dp, HealthColors.CardBorder)
    ) {
        Column {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(HealthColors.WaterSoftBg)
                    .padding(horizontal = 14.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        AppIcons.DirectionsRun,
                        contentDescription = null,
                        tint = HealthColors.WaterBlue,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(Modifier.width(6.dp))
                    Text(
                        text = "运动消耗",
                        fontSize = 15.sp,
                        fontWeight = FontWeight.Bold,
                        color = HealthColors.WaterBlue
                    )
                    Spacer(Modifier.width(8.dp))
                    Text(
                        text = "${FormatUtils.fmt1(totalBurnedKcal)}千卡",
                        fontSize = 13.sp,
                        color = HealthColors.ExerciseBlue
                    )
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = Color.White.copy(alpha = 0.85f),
                        modifier = Modifier
                            .clip(RoundedCornerShape(12.dp))
                            .clickable { onImportWorkoutFile() }
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                AppIcons.FileUpload,
                                contentDescription = "导入运动文件",
                                tint = HealthColors.WaterBlue,
                                modifier = Modifier.size(14.dp)
                            )
                            Spacer(Modifier.width(4.dp))
                            Text(
                                text = "导入TCX/GPX",
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Medium,
                                color = HealthColors.WaterBlue
                            )
                        }
                    }
                    Spacer(Modifier.width(4.dp))
                    IconButton(onClick = onAddExercise, modifier = Modifier.size(30.dp)) {
                        Icon(Icons.Rounded.Add, contentDescription = "添加运动", tint = HealthColors.WaterBlue, modifier = Modifier.size(20.dp))
                    }
                }
            }

            if (logs.isEmpty()) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = "暂无运动记录，可手动添加或导入 .tcx / .gpx 运动文件",
                        fontSize = 12.sp,
                        color = HealthColors.TextMuted,
                        modifier = Modifier.weight(1f)
                    )
                    Text(
                        text = "导入文件 >",
                        fontSize = 12.sp,
                        color = HealthColors.WaterBlue,
                        fontWeight = FontWeight.Medium,
                        modifier = Modifier
                            .clickable { onImportWorkoutFile() }
                            .padding(start = 8.dp)
                    )
                }
            } else {
                logs.forEachIndexed { idx, log ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text(
                                    text = log.exerciseName,
                                    fontSize = 15.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = HealthColors.TextPrimary
                                )
                                if (log.externalSource != ExerciseSource.MANUAL) {
                                    Spacer(Modifier.width(6.dp))
                                    Surface(
                                        shape = RoundedCornerShape(8.dp),
                                        color = HealthColors.WaterSoftBg
                                    ) {
                                        Text(
                                            text = ExerciseSource.displayLabel(log.externalSource),
                                            fontSize = 10.sp,
                                            color = HealthColors.WaterBlue,
                                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                        )
                                    }
                                }
                            }
                            Spacer(Modifier.height(3.dp))
                            val details = buildList {
                                add("${log.durationMinutes} 分钟")
                                FormatUtils.fmtDistanceKm(log.distanceMeters)?.let { add(it) }
                                log.steps?.takeIf { it > 0 }?.let { add("$it 步") }
                            }.joinToString(" · ")
                            Text(details, fontSize = 12.sp, color = HealthColors.TextSecondary)
                        }
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Column(horizontalAlignment = Alignment.End) {
                                Text(
                                    text = "-${FormatUtils.fmt1(log.caloriesBurned)}",
                                    fontSize = 16.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = HealthColors.WaterBlue
                                )
                                Text("千卡", fontSize = 10.sp, color = HealthColors.WaterBlue)
                            }
                            Spacer(Modifier.width(6.dp))
                            IconButton(onClick = { onDeleteLog(log.id) }, modifier = Modifier.size(28.dp)) {
                                Icon(
                                    AppIcons.DeleteOutline,
                                    contentDescription = "删除运动",
                                    tint = HealthColors.TextMuted,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        }
                    }
                    if (idx < logs.lastIndex) {
                        HorizontalDivider(color = HealthColors.SubtleDivider, modifier = Modifier.padding(horizontal = 16.dp))
                    }
                }
            }
        }
    }
}

@Composable
private fun QuickAddActionChip(
    label: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    color: Color,
    onClick: () -> Unit
) {
    Surface(
        shape = RoundedCornerShape(22.dp),
        color = Color.White,
        shadowElevation = 4.dp,
        border = BorderStroke(1.dp, HealthColors.CardBorder),
        modifier = Modifier
            .clip(RoundedCornerShape(22.dp))
            .clickable { onClick() }
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(icon, contentDescription = null, tint = color, modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(8.dp))
            Text(label, fontSize = 13.sp, fontWeight = FontWeight.SemiBold, color = HealthColors.TextPrimary)
        }
    }
}

private fun defaultMealForCurrentHour(): MealType {
    val h = java.time.LocalTime.now().hour
    return when {
        h < 10 -> MealType.BREAKFAST
        h < 15 -> MealType.LUNCH
        h < 21 -> MealType.DINNER
        else -> MealType.SNACK
    }
}
