package com.ningfive.healthapp.ui.screen.ai

import android.Manifest
import android.content.pm.PackageManager
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.ningfive.healthapp.data.ai.AiScanMode
import com.ningfive.healthapp.data.ai.HealthGrade
import com.ningfive.healthapp.data.ai.ImagePreprocessor
import com.ningfive.healthapp.data.ai.IngredientsAnalysisResult
import com.ningfive.healthapp.data.ai.MealRecognitionResult
import com.ningfive.healthapp.data.ai.NutritionLabelResult
import com.ningfive.healthapp.data.ai.RecognizedMealItem
import com.ningfive.healthapp.data.ai.RecognizedWorkoutItem
import com.ningfive.healthapp.data.ai.WorkoutRecognitionResult
import com.ningfive.healthapp.data.local.entity.ExerciseItemEntity
import com.ningfive.healthapp.data.local.entity.FoodCategory
import com.ningfive.healthapp.data.local.entity.FoodItemEntity
import com.ningfive.healthapp.data.local.entity.MealType
import com.ningfive.healthapp.ui.components.CatalogExerciseSearchDialog
import com.ningfive.healthapp.ui.components.CatalogFoodSearchDialog
import com.ningfive.healthapp.ui.components.ConfirmNewExercisesToLibraryDialog
import com.ningfive.healthapp.ui.components.ConfirmNewFoodsToLibraryDialog
import com.ningfive.healthapp.ui.components.NewExerciseLibraryDraft
import com.ningfive.healthapp.ui.theme.AppIcons
import com.ningfive.healthapp.ui.theme.FormatUtils
import com.ningfive.healthapp.ui.theme.HealthCard
import com.ningfive.healthapp.ui.theme.HealthColors
import java.time.LocalDate
import kotlin.math.roundToInt

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AiVisionSheet(
    viewModel: AiVisionViewModel,
    initialMode: AiScanMode,
    targetDate: LocalDate,
    targetMealType: MealType,
    onOpenAiSettings: () -> Unit,
    onCompletedMessage: (String) -> Unit,
    onDismiss: () -> Unit
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    var pendingCameraUriStr by rememberSaveable { mutableStateOf<String?>(null) }

    LaunchedEffect(initialMode, targetDate, targetMealType) {
        viewModel.prepareSession(initialMode, targetDate, targetMealType)
    }

    val takePictureLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.TakePicture()
    ) { success ->
        val uri = pendingCameraUriStr?.let { Uri.parse(it) }
        if (success && uri != null) {
            viewModel.onImageSelected(uri)
        }
    }

    fun launchCameraCapture() {
        val uri = ImagePreprocessor.createTempCaptureUri(context)
        pendingCameraUriStr = uri.toString()
        takePictureLauncher.launch(uri)
    }

    val cameraPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            launchCameraCapture()
        }
    }

    val galleryPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            viewModel.onImageSelected(uri)
        }
    }

    fun requestCameraAndCapture() {
        val hasPerm = ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.CAMERA
        ) == PackageManager.PERMISSION_GRANTED
        if (hasPerm) {
            launchCameraCapture()
        } else {
            cameraPermissionLauncher.launch(Manifest.permission.CAMERA)
        }
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = HealthColors.PageBg,
        shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .fillMaxHeight(0.92f)
                .navigationBarsPadding()
                .padding(horizontal = 16.dp)
        ) {
            // Top Header
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(
                        modifier = Modifier
                            .size(34.dp)
                            .clip(CircleShape)
                            .background(HealthColors.SoftGreenBg),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            AppIcons.Sparkle,
                            contentDescription = null,
                            tint = HealthColors.PrimaryGreenDeep,
                            modifier = Modifier.size(19.dp)
                        )
                    }
                    Spacer(Modifier.width(8.dp))
                    Column {
                        Text(
                            text = "AI 拍照识图分析",
                            fontSize = 18.sp,
                            fontWeight = FontWeight.Bold,
                            color = HealthColors.TextPrimary
                        )
                        Text(
                            text = "${state.aiConfig.providerPreset.shortName} · ${state.aiConfig.modelName}",
                            fontSize = 11.sp,
                            color = HealthColors.PrimaryGreenDeep
                        )
                    }
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    TextButton(onClick = {
                        onDismiss()
                        onOpenAiSettings()
                    }) {
                        Text("API配置", fontSize = 12.sp, color = HealthColors.PrimaryGreenDeep)
                    }
                    IconButton(onClick = onDismiss) {
                        Icon(Icons.Rounded.Close, contentDescription = "关闭")
                    }
                }
            }

            Spacer(Modifier.height(6.dp))

            // 3-Mode Segmented Selector
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = HealthColors.SegmentedBg,
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier.padding(4.dp),
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    AiScanMode.entries.forEach { mode ->
                        val selected = state.mode == mode
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = if (selected) Color.White else Color.Transparent,
                            shadowElevation = if (selected) 1.dp else 0.dp,
                            modifier = Modifier
                                .weight(1f)
                                .clip(RoundedCornerShape(12.dp))
                                .clickable { viewModel.selectMode(mode) }
                        ) {
                            Row(
                                modifier = Modifier.padding(vertical = 9.dp, horizontal = 6.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.Center
                            ) {
                                val icon = when (mode) {
                                    AiScanMode.MEAL_CALORIE -> AppIcons.PhotoCamera
                                    AiScanMode.NUTRITION_LABEL -> AppIcons.Receipt
                                    AiScanMode.INGREDIENTS -> AppIcons.Science
                                    AiScanMode.WORKOUT_CAPTURE -> AppIcons.DirectionsRun
                                }
                                Icon(
                                    imageVector = icon,
                                    contentDescription = null,
                                    tint = if (selected) {
                                        if (mode == AiScanMode.WORKOUT_CAPTURE) HealthColors.WaterBlue else HealthColors.PrimaryGreenDeep
                                    } else HealthColors.TextSecondary,
                                    modifier = Modifier.size(14.dp)
                                )
                                Spacer(Modifier.width(3.dp))
                                Text(
                                    text = mode.shortTitle,
                                    fontSize = 11.sp,
                                    fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                                    color = if (selected) {
                                        if (mode == AiScanMode.WORKOUT_CAPTURE) HealthColors.WaterBlue else HealthColors.PrimaryGreenDeep
                                    } else HealthColors.TextSecondary,
                                    maxLines = 1,
                                    softWrap = false
                                )
                            }
                        }
                    }
                }
            }

            Spacer(Modifier.height(8.dp))

            // Scrollable Main Body
            Column(
                modifier = Modifier
                    .weight(1f)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Text(
                    text = state.mode.subtitle,
                    fontSize = 12.sp,
                    color = HealthColors.TextSecondary
                )

                // API Key Missing Banner
                if (!state.aiConfig.isConfigured) {
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = Color(0xFFFFF8E7),
                        border = BorderStroke(1.dp, HealthColors.StatusOrange.copy(alpha = 0.45f)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "请先配置你的 AI 视觉 API Key",
                                    fontSize = 13.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = HealthColors.StatusOrange
                                )
                                Spacer(Modifier.height(2.dp))
                                Text(
                                    text = "默认预置 DeepSeek（deepseek-flash），也支持通义千问/智谱/豆包/OpenAI 等自填接口。",
                                    fontSize = 11.sp,
                                    color = HealthColors.TextSecondary
                                )
                            }
                            Spacer(Modifier.width(8.dp))
                            Button(
                                onClick = {
                                    onDismiss()
                                    onOpenAiSettings()
                                },
                                shape = RoundedCornerShape(12.dp),
                                colors = ButtonDefaults.buttonColors(containerColor = HealthColors.StatusOrange),
                                contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 12.dp, vertical = 6.dp)
                            ) {
                                Text("去配置", fontSize = 12.sp, color = Color.White)
                            }
                        }
                    }
                }

                // Image Picker / Preview Card
                HealthCard(contentPadding = 12.dp) {
                    val bitmap = state.previewBitmap
                    if (bitmap != null) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(176.dp)
                                .clip(RoundedCornerShape(14.dp))
                                .background(HealthColors.SegmentedBg)
                        ) {
                            Image(
                                bitmap = bitmap.asImageBitmap(),
                                contentDescription = "待识别图片",
                                contentScale = ContentScale.Crop,
                                modifier = Modifier.fillMaxWidth().height(176.dp)
                            )
                            Row(
                                modifier = Modifier
                                    .align(Alignment.BottomEnd)
                                    .padding(8.dp),
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Surface(
                                    shape = RoundedCornerShape(12.dp),
                                    color = Color.Black.copy(alpha = 0.62f),
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(12.dp))
                                        .clickable { requestCameraAndCapture() }
                                ) {
                                    Text(
                                        "重拍",
                                        fontSize = 11.sp,
                                        color = Color.White,
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                                    )
                                }
                                Surface(
                                    shape = RoundedCornerShape(12.dp),
                                    color = Color.Black.copy(alpha = 0.62f),
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(12.dp))
                                        .clickable {
                                            galleryPickerLauncher.launch(
                                                PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                                            )
                                        }
                                ) {
                                    Text(
                                        "换图",
                                        fontSize = 11.sp,
                                        color = Color.White,
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                                    )
                                }
                            }
                        }
                    } else {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Surface(
                                shape = RoundedCornerShape(16.dp),
                                color = HealthColors.SoftGreenBg,
                                border = BorderStroke(1.dp, HealthColors.PrimaryGreen.copy(alpha = 0.35f)),
                                modifier = Modifier
                                    .weight(1f)
                                    .clip(RoundedCornerShape(16.dp))
                                    .clickable { requestCameraAndCapture() }
                            ) {
                                Column(
                                    modifier = Modifier.padding(vertical = 20.dp),
                                    horizontalAlignment = Alignment.CenterHorizontally
                                ) {
                                    Icon(
                                        AppIcons.PhotoCamera,
                                        contentDescription = null,
                                        tint = HealthColors.PrimaryGreenDeep,
                                        modifier = Modifier.size(28.dp)
                                    )
                                    Spacer(Modifier.height(6.dp))
                                    Text("立即拍照", fontSize = 14.sp, fontWeight = FontWeight.Bold, color = HealthColors.PrimaryGreenDeep)
                                    Text("对准食物或包装表", fontSize = 11.sp, color = HealthColors.TextSecondary)
                                }
                            }
                            Surface(
                                shape = RoundedCornerShape(16.dp),
                                color = HealthColors.WaterSoftBg,
                                border = BorderStroke(1.dp, HealthColors.WaterBlue.copy(alpha = 0.35f)),
                                modifier = Modifier
                                    .weight(1f)
                                    .clip(RoundedCornerShape(16.dp))
                                    .clickable {
                                        galleryPickerLauncher.launch(
                                            PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                                        )
                                    }
                            ) {
                                Column(
                                    modifier = Modifier.padding(vertical = 20.dp),
                                    horizontalAlignment = Alignment.CenterHorizontally
                                ) {
                                    Icon(
                                        AppIcons.PhotoLibrary,
                                        contentDescription = null,
                                        tint = HealthColors.WaterBlue,
                                        modifier = Modifier.size(28.dp)
                                    )
                                    Spacer(Modifier.height(6.dp))
                                    Text("相册选图", fontSize = 14.sp, fontWeight = FontWeight.Bold, color = HealthColors.WaterBlue)
                                    Text("支持外卖截图/照片", fontSize = 11.sp, color = HealthColors.TextSecondary)
                                }
                            }
                        }
                    }

                    Spacer(Modifier.height(10.dp))

                    OutlinedTextField(
                        value = state.userHint,
                        onValueChange = viewModel::updateUserHint,
                        placeholder = { Text(state.mode.hintPlaceholder, fontSize = 12.sp) },
                        singleLine = true,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.fillMaxWidth()
                    )

                    Spacer(Modifier.height(10.dp))

                    Button(
                        onClick = viewModel::analyzeCurrentImage,
                        enabled = !state.isAnalyzing && state.selectedImageUri != null,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp),
                        shape = RoundedCornerShape(24.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = HealthColors.PrimaryGreen)
                    ) {
                        if (state.isAnalyzing) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(18.dp),
                                strokeWidth = 2.dp,
                                color = Color.White
                            )
                            Spacer(Modifier.width(8.dp))
                            Text(
                                text = "正在调用 ${state.aiConfig.modelName} 识别...",
                                color = Color.White,
                                fontWeight = FontWeight.Bold
                            )
                        } else {
                            Icon(AppIcons.Sparkle, contentDescription = null, tint = Color.White, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text(
                                text = "开始${state.mode.title}",
                                color = Color.White,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }

                    Spacer(Modifier.height(4.dp))
                    Text(
                        text = "隐私提示：照片仅在点击识别后经压缩直连你自填的 API 接口，不经任何第三方中转。",
                        fontSize = 10.sp,
                        color = HealthColors.TextMuted,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.fillMaxWidth()
                    )
                }

                // Error Banner
                state.errorMessage?.let { err ->
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = Color(0xFFFFF1F1),
                        border = BorderStroke(1.dp, HealthColors.StatusRed.copy(alpha = 0.4f)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.padding(12.dp)) {
                            Text(
                                text = err,
                                fontSize = 12.sp,
                                color = HealthColors.StatusRed,
                                fontWeight = FontWeight.Medium
                            )
                        }
                    }
                }

                // Mode-Specific Result Area
                when (state.mode) {
                    AiScanMode.MEAL_CALORIE -> {
                        state.mealResult?.let { result ->
                            MealResultSection(
                                result = result,
                                allFoods = state.allFoods,
                                selectedMealType = state.targetMealType,
                                onSelectMealType = viewModel::updateTargetMealType,
                                onToggleItem = viewModel::toggleMealItemSelected,
                                onAdjustGrams = viewModel::updateMealItemGrams,
                                onBindToCatalogFood = viewModel::bindMealItemToFood,
                                onDetachCatalogFood = viewModel::detachMealItemFromCatalog,
                                onCommit = { confirmedMap ->
                                    viewModel.commitSelectedMealItems(confirmedMap) { msg ->
                                        onCompletedMessage(msg)
                                        onDismiss()
                                    }
                                }
                            )
                        }
                    }

                    AiScanMode.NUTRITION_LABEL -> {
                        state.labelResult?.let { result ->
                            NutritionLabelResultSection(
                                result = result,
                                selectedMealType = state.targetMealType,
                                onSelectMealType = viewModel::updateTargetMealType,
                                onUseExistingMatched = { foodId, servingGrams ->
                                    viewModel.logExistingMatchedLabelFood(foodId, servingGrams) { msg ->
                                        onCompletedMessage(msg)
                                        onDismiss()
                                    }
                                },
                                onSaveOnly = { edited ->
                                    viewModel.saveLabelFood(edited, alsoLogToMeal = false) { msg ->
                                        onCompletedMessage(msg)
                                        onDismiss()
                                    }
                                },
                                onSaveAndLog = { edited ->
                                    viewModel.saveLabelFood(edited, alsoLogToMeal = true) { msg ->
                                        onCompletedMessage(msg)
                                        onDismiss()
                                    }
                                }
                            )
                        }
                    }

                    AiScanMode.INGREDIENTS -> {
                        state.ingredientsResult?.let { result ->
                            IngredientsResultSection(
                                result = result,
                                onImportExtractedNutrition = {
                                    viewModel.promoteExtractedNutritionToLabelMode()
                                }
                            )
                        }
                    }

                    AiScanMode.WORKOUT_CAPTURE -> {
                        state.workoutResult?.let { result ->
                            WorkoutResultSection(
                                result = result,
                                allExercises = state.allExercises,
                                onToggleItem = viewModel::toggleWorkoutItemSelected,
                                onAdjustDuration = viewModel::updateWorkoutItemDuration,
                                onAdjustCalories = viewModel::updateWorkoutItemCalories,
                                onBindToCatalogExercise = viewModel::bindWorkoutItemToExercise,
                                onDetachCatalogExercise = viewModel::detachWorkoutItemFromCatalog,
                                onCommit = { confirmedMap ->
                                    viewModel.commitSelectedWorkoutItems(confirmedMap) { msg ->
                                        onCompletedMessage(msg)
                                        onDismiss()
                                    }
                                }
                            )
                        }
                    }
                }

                Spacer(Modifier.height(20.dp))
            }
        }
    }
}

@Composable
private fun MealResultSection(
    result: MealRecognitionResult,
    allFoods: List<FoodItemEntity>,
    selectedMealType: MealType,
    onSelectMealType: (MealType) -> Unit,
    onToggleItem: (String) -> Unit,
    onAdjustGrams: (String, Float) -> Unit,
    onBindToCatalogFood: (String, FoodItemEntity) -> Unit,
    onDetachCatalogFood: (String) -> Unit,
    onCommit: (Map<String, FoodItemEntity>) -> Unit
) {
    val selectedItems = result.items.filter { it.selected }
    val matchedSelectedCount = selectedItems.count { it.isMatchedInCatalog }
    val unmatchedSelected = selectedItems.filter { !it.isMatchedInCatalog }
    val totalKcal = selectedItems.sumOf { it.totalKcal.toDouble() }.toFloat()
    val totalCarbs = selectedItems.sumOf { it.totalCarbs.toDouble() }.toFloat()
    val totalProtein = selectedItems.sumOf { it.totalProtein.toDouble() }.toFloat()
    val totalFat = selectedItems.sumOf { it.totalFat.toDouble() }.toFloat()

    var pickingFoodForItem by remember { mutableStateOf<RecognizedMealItem?>(null) }
    var showConfirmNewFoodsDialog by remember { mutableStateOf(false) }

    HealthCard(contentPadding = 14.dp) {
        Text("识别结果与食物库优先匹配", fontSize = 15.sp, fontWeight = FontWeight.Bold, color = HealthColors.TextPrimary)
        Spacer(Modifier.height(4.dp))
        Text(result.summary, fontSize = 12.sp, color = HealthColors.PrimaryGreenDeep)
        Spacer(Modifier.height(6.dp))

        Surface(
            shape = RoundedCornerShape(10.dp),
            color = if (unmatchedSelected.isEmpty()) HealthColors.SoftGreenBg else Color(0xFFFFF8E7),
            border = BorderStroke(
                1.dp,
                if (unmatchedSelected.isEmpty()) HealthColors.PrimaryGreen.copy(alpha = 0.3f) else HealthColors.StatusOrange.copy(alpha = 0.4f)
            ),
            modifier = Modifier.fillMaxWidth()
        ) {
            Text(
                text = if (unmatchedSelected.isEmpty()) {
                    "✓ 已选 ${selectedItems.size} 项全部命中本地/自建食物库，可直接按库内数据记入${selectedMealType.label}。"
                } else {
                    "已匹配库内 $matchedSelectedCount 项，另有 ${unmatchedSelected.size} 项未收录：记录前会先让你核对调节并归入「自建食物库」。"
                },
                fontSize = 11.sp,
                lineHeight = 15.sp,
                color = if (unmatchedSelected.isEmpty()) HealthColors.PrimaryGreenDeep else HealthColors.StatusOrange,
                modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp)
            )
        }
        Spacer(Modifier.height(10.dp))

        // Target meal selector
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            MealType.entries.forEach { meal ->
                FilterChip(
                    selected = selectedMealType == meal,
                    onClick = { onSelectMealType(meal) },
                    label = { Text(meal.label, fontSize = 12.sp) },
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = HealthColors.PrimaryGreen,
                        selectedLabelColor = Color.White
                    )
                )
            }
        }

        Spacer(Modifier.height(8.dp))

        result.items.forEachIndexed { idx, item ->
            if (idx > 0) {
                HorizontalDivider(color = HealthColors.SubtleDivider, modifier = Modifier.padding(vertical = 8.dp))
            }
            Column(modifier = Modifier.fillMaxWidth()) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Checkbox(
                        checked = item.selected,
                        onCheckedChange = { onToggleItem(item.id) },
                        colors = CheckboxDefaults.colors(checkedColor = HealthColors.PrimaryGreen)
                    )
                    Column(modifier = Modifier.weight(1f)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(
                                text = item.name,
                                fontSize = 14.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = HealthColors.TextPrimary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f, fill = false)
                            )
                            if (item.brand.isNotBlank()) {
                                Spacer(Modifier.width(5.dp))
                                Surface(shape = RoundedCornerShape(6.dp), color = HealthColors.SoftGreenBg) {
                                    Text(
                                        item.brand,
                                        fontSize = 10.sp,
                                        color = HealthColors.PrimaryGreenDeep,
                                        modifier = Modifier.padding(horizontal = 5.dp, vertical = 1.dp)
                                    )
                                }
                            }
                        }
                        Spacer(Modifier.height(3.dp))
                        // Library match badge
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Surface(
                                shape = RoundedCornerShape(6.dp),
                                color = when {
                                    !item.isMatchedInCatalog -> Color(0xFFFFF4E5)
                                    item.matchedFoodIsCustom -> HealthColors.WaterSoftBg
                                    else -> HealthColors.SoftGreenBg
                                }
                            ) {
                                Text(
                                    text = when {
                                        !item.isMatchedInCatalog -> "未收录 · 待归入自建库"
                                        item.matchedFoodIsCustom -> "已匹配自建库"
                                        else -> "已匹配本地库"
                                    },
                                    fontSize = 10.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = when {
                                        !item.isMatchedInCatalog -> HealthColors.StatusOrange
                                        item.matchedFoodIsCustom -> HealthColors.WaterBlue
                                        else -> HealthColors.PrimaryGreenDeep
                                    },
                                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                )
                            }
                            Text(
                                text = if (item.isMatchedInCatalog) "换库内食物" else "手动从库查找",
                                fontSize = 10.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = HealthColors.WaterBlue,
                                modifier = Modifier
                                    .clip(RoundedCornerShape(6.dp))
                                    .clickable { pickingFoodForItem = item }
                                    .padding(horizontal = 4.dp, vertical = 2.dp)
                            )
                            if (item.isMatchedInCatalog) {
                                Text(
                                    text = "改为新建",
                                    fontSize = 10.sp,
                                    color = HealthColors.TextMuted,
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(6.dp))
                                        .clickable { onDetachCatalogFood(item.id) }
                                        .padding(horizontal = 4.dp, vertical = 2.dp)
                                )
                            }
                        }
                        Spacer(Modifier.height(2.dp))
                        Text(
                            text = "碳水 ${FormatUtils.fmt1(item.totalCarbs)}g · 蛋白 ${FormatUtils.fmt1(item.totalProtein)}g · 脂肪 ${FormatUtils.fmt1(item.totalFat)}g",
                            fontSize = 11.sp,
                            color = HealthColors.TextSecondary
                        )
                        if (item.note.isNotBlank()) {
                            Text(item.note, fontSize = 10.sp, color = HealthColors.TextMuted)
                        }
                    }
                    Text(
                        text = "${item.totalKcal.roundToInt()}千卡",
                        fontSize = 15.sp,
                        fontWeight = FontWeight.Bold,
                        color = HealthColors.PrimaryGreenDeep
                    )
                }

                // Weight Stepper Row
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = 42.dp, top = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text("估算克重：", fontSize = 11.sp, color = HealthColors.TextSecondary)
                    Surface(
                        shape = CircleShape,
                        color = HealthColors.SegmentedBg,
                        modifier = Modifier
                            .size(26.dp)
                            .clip(CircleShape)
                            .clickable { onAdjustGrams(item.id, (item.estimatedGrams - 20f).coerceAtLeast(10f)) }
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(AppIcons.Remove, contentDescription = "减克重", modifier = Modifier.size(14.dp))
                        }
                    }
                    Text(
                        text = "${item.estimatedGrams.roundToInt()} g",
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Bold,
                        color = HealthColors.TextPrimary
                    )
                    Surface(
                        shape = CircleShape,
                        color = HealthColors.SegmentedBg,
                        modifier = Modifier
                            .size(26.dp)
                            .clip(CircleShape)
                            .clickable { onAdjustGrams(item.id, item.estimatedGrams + 20f) }
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(Icons.Rounded.Add, contentDescription = "加克重", modifier = Modifier.size(14.dp))
                        }
                    }
                    Spacer(Modifier.weight(1f))
                    Text(
                        text = "${FormatUtils.fmt1(item.kcalPer100g)}千卡/100g",
                        fontSize = 10.sp,
                        color = HealthColors.TextMuted
                    )
                }
            }
        }

        Spacer(Modifier.height(12.dp))
        Surface(
            shape = RoundedCornerShape(14.dp),
            color = HealthColors.SoftGreenBg,
            modifier = Modifier.fillMaxWidth()
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "已选 ${selectedItems.size} 项 · 碳水 ${FormatUtils.fmt1(totalCarbs)}g / 蛋白 ${FormatUtils.fmt1(totalProtein)}g / 脂肪 ${FormatUtils.fmt1(totalFat)}g",
                        fontSize = 11.sp,
                        color = HealthColors.PrimaryGreenDeep
                    )
                }
                Spacer(Modifier.width(6.dp))
                Text(
                    text = "${totalKcal.roundToInt()} 千卡",
                    fontSize = 17.sp,
                    fontWeight = FontWeight.Bold,
                    color = HealthColors.PrimaryGreenDeep
                )
            }
        }

        Spacer(Modifier.height(10.dp))
        Button(
            onClick = {
                if (unmatchedSelected.isNotEmpty()) {
                    showConfirmNewFoodsDialog = true
                } else {
                    onCommit(emptyMap())
                }
            },
            enabled = selectedItems.isNotEmpty(),
            modifier = Modifier
                .fillMaxWidth()
                .height(48.dp),
            shape = RoundedCornerShape(24.dp),
            colors = ButtonDefaults.buttonColors(containerColor = HealthColors.PrimaryGreen)
        ) {
            Text(
                text = if (unmatchedSelected.isNotEmpty()) {
                    "下一步：确认 ${unmatchedSelected.size} 项入自建库并记入${selectedMealType.label}"
                } else {
                    "一键记入${selectedMealType.label}（${totalKcal.roundToInt()} 千卡）"
                },
                color = Color.White,
                fontWeight = FontWeight.Bold,
                fontSize = 13.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }

    pickingFoodForItem?.let { item ->
        CatalogFoodSearchDialog(
            initialQuery = item.name,
            foods = allFoods,
            onSelect = { food ->
                onBindToCatalogFood(item.id, food)
                pickingFoodForItem = null
            },
            onDismiss = { pickingFoodForItem = null }
        )
    }

    if (showConfirmNewFoodsDialog && unmatchedSelected.isNotEmpty()) {
        ConfirmNewFoodsToLibraryDialog(
            unmatchedItems = unmatchedSelected,
            targetMealLabel = selectedMealType.label,
            allFoods = allFoods,
            onDismiss = { showConfirmNewFoodsDialog = false },
            onConfirm = { confirmedMap ->
                showConfirmNewFoodsDialog = false
                onCommit(confirmedMap)
            }
        )
    }
}

@Composable
private fun WorkoutResultSection(
    result: WorkoutRecognitionResult,
    allExercises: List<ExerciseItemEntity>,
    onToggleItem: (String) -> Unit,
    onAdjustDuration: (String, Int) -> Unit,
    onAdjustCalories: (String, Float) -> Unit,
    onBindToCatalogExercise: (String, ExerciseItemEntity) -> Unit,
    onDetachCatalogExercise: (String) -> Unit,
    onCommit: (Map<String, ExerciseItemEntity>) -> Unit
) {
    val selectedItems = result.items.filter { it.selected }
    val matchedCount = selectedItems.count { it.isMatchedInCatalog }
    val unmatchedSelected = selectedItems.filter { !it.isMatchedInCatalog }
    val totalBurn = selectedItems.sumOf { it.caloriesBurned.toDouble() }.toFloat()

    var pickingForItem by remember { mutableStateOf<RecognizedWorkoutItem?>(null) }
    var showConfirmNewExercisesDialog by remember { mutableStateOf(false) }

    HealthCard(contentPadding = 14.dp) {
        Text("运动识别结果与运动库优先匹配", fontSize = 15.sp, fontWeight = FontWeight.Bold, color = HealthColors.TextPrimary)
        Spacer(Modifier.height(4.dp))
        Text(result.summary, fontSize = 12.sp, color = HealthColors.WaterBlue)
        Spacer(Modifier.height(6.dp))

        Surface(
            shape = RoundedCornerShape(10.dp),
            color = if (unmatchedSelected.isEmpty()) HealthColors.WaterSoftBg else Color(0xFFFFF8E7),
            border = BorderStroke(
                1.dp,
                if (unmatchedSelected.isEmpty()) HealthColors.WaterBlue.copy(alpha = 0.3f) else HealthColors.StatusOrange.copy(alpha = 0.4f)
            ),
            modifier = Modifier.fillMaxWidth()
        ) {
            Text(
                text = if (unmatchedSelected.isEmpty()) {
                    "✓ 已选 ${selectedItems.size} 项运动全部命中本地/自建运动库，可直接记录消耗。"
                } else {
                    "已匹配库内 $matchedCount 项，另有 ${unmatchedSelected.size} 项未收录：记录前会先让你核对调节并归入「自建运动库」。"
                },
                fontSize = 11.sp,
                lineHeight = 15.sp,
                color = if (unmatchedSelected.isEmpty()) HealthColors.WaterBlue else HealthColors.StatusOrange,
                modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp)
            )
        }
        Spacer(Modifier.height(10.dp))

        result.items.forEachIndexed { idx, item ->
            if (idx > 0) {
                HorizontalDivider(color = HealthColors.SubtleDivider, modifier = Modifier.padding(vertical = 8.dp))
            }
            Column(modifier = Modifier.fillMaxWidth()) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Checkbox(
                        checked = item.selected,
                        onCheckedChange = { onToggleItem(item.id) },
                        colors = CheckboxDefaults.colors(checkedColor = HealthColors.WaterBlue)
                    )
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = item.name,
                            fontSize = 14.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = HealthColors.TextPrimary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Spacer(Modifier.height(3.dp))
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Surface(
                                shape = RoundedCornerShape(6.dp),
                                color = when {
                                    !item.isMatchedInCatalog -> Color(0xFFFFF4E5)
                                    item.matchedExerciseIsCustom -> HealthColors.WaterSoftBg
                                    else -> HealthColors.SoftGreenBg
                                }
                            ) {
                                Text(
                                    text = when {
                                        !item.isMatchedInCatalog -> "未收录 · 待归入自建运动库"
                                        item.matchedExerciseIsCustom -> "已匹配自建运动库"
                                        else -> "已匹配本地运动库"
                                    },
                                    fontSize = 10.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = when {
                                        !item.isMatchedInCatalog -> HealthColors.StatusOrange
                                        item.matchedExerciseIsCustom -> HealthColors.WaterBlue
                                        else -> HealthColors.PrimaryGreenDeep
                                    },
                                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                )
                            }
                            Text(
                                text = if (item.isMatchedInCatalog) "换库内运动" else "从运动库查找",
                                fontSize = 10.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = HealthColors.WaterBlue,
                                modifier = Modifier
                                    .clip(RoundedCornerShape(6.dp))
                                    .clickable { pickingForItem = item }
                                    .padding(horizontal = 4.dp, vertical = 2.dp)
                            )
                            if (item.isMatchedInCatalog) {
                                Text(
                                    text = "改为新建",
                                    fontSize = 10.sp,
                                    color = HealthColors.TextMuted,
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(6.dp))
                                        .clickable { onDetachCatalogExercise(item.id) }
                                        .padding(horizontal = 4.dp, vertical = 2.dp)
                                )
                            }
                        }
                        if (item.note.isNotBlank()) {
                            Spacer(Modifier.height(2.dp))
                            Text(item.note, fontSize = 10.sp, color = HealthColors.TextMuted)
                        }
                    }
                    Text(
                        text = "${item.caloriesBurned.roundToInt()}千卡",
                        fontSize = 15.sp,
                        fontWeight = FontWeight.Bold,
                        color = HealthColors.WaterBlue
                    )
                }

                // Duration & Calories Steppers
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = 42.dp, top = 5.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text("时长：", fontSize = 11.sp, color = HealthColors.TextSecondary)
                    Surface(
                        shape = CircleShape,
                        color = HealthColors.SegmentedBg,
                        modifier = Modifier
                            .size(24.dp)
                            .clip(CircleShape)
                            .clickable { onAdjustDuration(item.id, (item.durationMinutes - 5).coerceAtLeast(1)) }
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(AppIcons.Remove, contentDescription = "减时长", modifier = Modifier.size(13.dp))
                        }
                    }
                    Text("${item.durationMinutes}分", fontSize = 12.sp, fontWeight = FontWeight.Bold, color = HealthColors.TextPrimary)
                    Surface(
                        shape = CircleShape,
                        color = HealthColors.SegmentedBg,
                        modifier = Modifier
                            .size(24.dp)
                            .clip(CircleShape)
                            .clickable { onAdjustDuration(item.id, item.durationMinutes + 5) }
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(Icons.Rounded.Add, contentDescription = "加时长", modifier = Modifier.size(13.dp))
                        }
                    }
                    Spacer(Modifier.width(6.dp))
                    Text("消耗：", fontSize = 11.sp, color = HealthColors.TextSecondary)
                    Surface(
                        shape = CircleShape,
                        color = HealthColors.SegmentedBg,
                        modifier = Modifier
                            .size(24.dp)
                            .clip(CircleShape)
                            .clickable { onAdjustCalories(item.id, (item.caloriesBurned - 20f).coerceAtLeast(5f)) }
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(AppIcons.Remove, contentDescription = "减热量", modifier = Modifier.size(13.dp))
                        }
                    }
                    Surface(
                        shape = CircleShape,
                        color = HealthColors.SegmentedBg,
                        modifier = Modifier
                            .size(24.dp)
                            .clip(CircleShape)
                            .clickable { onAdjustCalories(item.id, item.caloriesBurned + 20f) }
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(Icons.Rounded.Add, contentDescription = "加热量", modifier = Modifier.size(13.dp))
                        }
                    }
                    Spacer(Modifier.weight(1f))
                    Text("MET ${FormatUtils.fmt1(item.metValue)}", fontSize = 10.sp, color = HealthColors.TextMuted)
                }
            }
        }

        Spacer(Modifier.height(12.dp))
        Button(
            onClick = {
                if (unmatchedSelected.isNotEmpty()) {
                    showConfirmNewExercisesDialog = true
                } else {
                    onCommit(emptyMap())
                }
            },
            enabled = selectedItems.isNotEmpty(),
            modifier = Modifier
                .fillMaxWidth()
                .height(48.dp),
            shape = RoundedCornerShape(24.dp),
            colors = ButtonDefaults.buttonColors(containerColor = HealthColors.WaterBlue)
        ) {
            Text(
                text = if (unmatchedSelected.isNotEmpty()) {
                    "下一步：确认 ${unmatchedSelected.size} 项入自建运动库并记录"
                } else {
                    "一键记录运动消耗（${totalBurn.roundToInt()} 千卡）"
                },
                color = Color.White,
                fontWeight = FontWeight.Bold,
                fontSize = 13.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }

    pickingForItem?.let { item ->
        CatalogExerciseSearchDialog(
            initialQuery = item.name,
            exercises = allExercises,
            onSelect = { ex ->
                onBindToCatalogExercise(item.id, ex)
                pickingForItem = null
            },
            onDismiss = { pickingForItem = null }
        )
    }

    if (showConfirmNewExercisesDialog && unmatchedSelected.isNotEmpty()) {
        ConfirmNewExercisesToLibraryDialog(
            drafts = unmatchedSelected.map { item ->
                NewExerciseLibraryDraft(
                    key = item.id,
                    name = item.name,
                    category = item.category,
                    metValue = item.metValue,
                    contextHint = "${item.durationMinutes}分钟 · ${item.caloriesBurned.roundToInt()}千卡"
                )
            },
            allExercises = allExercises,
            confirmButtonText = "确认入库并记录运动",
            onDismiss = { showConfirmNewExercisesDialog = false },
            onConfirm = { confirmedMap ->
                showConfirmNewExercisesDialog = false
                onCommit(confirmedMap)
            }
        )
    }
}

@Composable
private fun NutritionLabelResultSection(
    result: NutritionLabelResult,
    selectedMealType: MealType,
    onSelectMealType: (MealType) -> Unit,
    onUseExistingMatched: (Long, Float) -> Unit,
    onSaveOnly: (NutritionLabelResult) -> Unit,
    onSaveAndLog: (NutritionLabelResult) -> Unit
) {
    var productName by remember(result) { mutableStateOf(result.productName) }
    var brand by remember(result) { mutableStateOf(result.brand) }
    var category by remember(result) { mutableStateOf(result.category) }
    var servingGrams by remember(result) { mutableStateOf(FormatUtils.fmt1(result.servingGrams)) }
    var kcal by remember(result) { mutableStateOf(FormatUtils.fmt1(result.kcalPer100g)) }
    var carbs by remember(result) { mutableStateOf(FormatUtils.fmt1(result.carbsPer100g)) }
    var protein by remember(result) { mutableStateOf(FormatUtils.fmt1(result.proteinPer100g)) }
    var fat by remember(result) { mutableStateOf(FormatUtils.fmt1(result.fatPer100g)) }
    var fiber by remember(result) { mutableStateOf(FormatUtils.fmt1(result.fiberPer100g)) }
    var sodiumMg by remember(result) { mutableStateOf(FormatUtils.fmt1(result.sodiumMgPer100g)) }

    fun buildEdited(): NutritionLabelResult {
        val naMg = sodiumMg.toFloatOrNull()?.coerceAtLeast(0f) ?: result.sodiumMgPer100g
        return result.copy(
            productName = productName.trim().ifBlank { "AI识别食品" },
            brand = brand.trim(),
            category = category,
            servingGrams = servingGrams.toFloatOrNull()?.coerceIn(1f, 3000f) ?: 100f,
            kcalPer100g = kcal.toFloatOrNull()?.coerceAtLeast(0f) ?: result.kcalPer100g,
            carbsPer100g = carbs.toFloatOrNull()?.coerceAtLeast(0f) ?: result.carbsPer100g,
            proteinPer100g = protein.toFloatOrNull()?.coerceAtLeast(0f) ?: result.proteinPer100g,
            fatPer100g = fat.toFloatOrNull()?.coerceAtLeast(0f) ?: result.fatPer100g,
            fiberPer100g = fiber.toFloatOrNull()?.coerceAtLeast(0f) ?: result.fiberPer100g,
            sodiumMgPer100g = naMg,
            mineralsPer100g = (naMg / 1000f).coerceAtLeast(result.mineralsPer100g)
        )
    }

    HealthCard(contentPadding = 14.dp) {
        Text("营养成分表识别结果（已统一至每100g）", fontSize = 15.sp, fontWeight = FontWeight.Bold, color = HealthColors.TextPrimary)
        Spacer(Modifier.height(6.dp))

        if (result.matchedFoodId != null && result.matchedFoodId > 0L) {
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = HealthColors.SoftGreenBg,
                border = BorderStroke(1.dp, HealthColors.PrimaryGreen.copy(alpha = 0.35f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "${if (result.matchedFoodIsCustom) "自建库" else "本地库"}已有「${result.matchedFoodName}」",
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold,
                            color = HealthColors.PrimaryGreenDeep
                        )
                        Text(
                            text = "可直接复用库内条目记入${selectedMealType.label}，或核对下方数值后新建自建食物。",
                            fontSize = 10.sp,
                            color = HealthColors.TextSecondary
                        )
                    }
                    Spacer(Modifier.width(6.dp))
                    Button(
                        onClick = {
                            onUseExistingMatched(
                                result.matchedFoodId,
                                servingGrams.toFloatOrNull()?.coerceIn(1f, 3000f) ?: result.servingGrams
                            )
                        },
                        shape = RoundedCornerShape(12.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = HealthColors.PrimaryGreen),
                        contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 10.dp, vertical = 4.dp)
                    ) {
                        Text("直接关联记录", fontSize = 11.sp, color = Color.White, fontWeight = FontWeight.Bold)
                    }
                }
            }
            Spacer(Modifier.height(8.dp))
        }

        Row(
            modifier = Modifier.horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            if (result.convertedFromKj) {
                Surface(shape = RoundedCornerShape(8.dp), color = HealthColors.SoftGreenBg) {
                    Text(
                        text = "已自动换算 ${FormatUtils.fmt1(result.rawEnergyValue)} kJ → 千卡",
                        fontSize = 11.sp,
                        color = HealthColors.PrimaryGreenDeep,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                    )
                }
            }
            if (result.normalizedFromServing) {
                Surface(shape = RoundedCornerShape(8.dp), color = HealthColors.WaterSoftBg) {
                    Text(
                        text = "已按每份 ${FormatUtils.fmt1(result.servingGrams)}g 折算每100g",
                        fontSize = 11.sp,
                        color = HealthColors.WaterBlue,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                    )
                }
            }
        }
        if (result.notes.isNotBlank()) {
            Spacer(Modifier.height(4.dp))
            Text(result.notes, fontSize = 11.sp, color = HealthColors.TextSecondary)
        }

        Spacer(Modifier.height(10.dp))

        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedTextField(
                value = productName,
                onValueChange = { productName = it },
                label = { Text("食物名称") },
                singleLine = true,
                modifier = Modifier.weight(1.4f)
            )
            OutlinedTextField(
                value = brand,
                onValueChange = { brand = it },
                label = { Text("品牌(选填)") },
                singleLine = true,
                modifier = Modifier.weight(1f)
            )
        }

        Spacer(Modifier.height(8.dp))
        Row(
            modifier = Modifier.horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            FoodCategory.entries.forEach { cat ->
                FilterChip(
                    selected = category == cat,
                    onClick = { category = cat },
                    label = { Text(cat.label, fontSize = 11.sp) }
                )
            }
        }

        Spacer(Modifier.height(8.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedTextField(
                value = kcal,
                onValueChange = { kcal = it },
                label = { Text("热量(千卡/100g)") },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                singleLine = true,
                modifier = Modifier.weight(1f)
            )
            OutlinedTextField(
                value = servingGrams,
                onValueChange = { servingGrams = it },
                label = { Text("单份克重(g)") },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                singleLine = true,
                modifier = Modifier.weight(1f)
            )
        }

        Spacer(Modifier.height(8.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            OutlinedTextField(
                value = carbs,
                onValueChange = { carbs = it },
                label = { Text("碳水g") },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                singleLine = true,
                modifier = Modifier.weight(1f)
            )
            OutlinedTextField(
                value = protein,
                onValueChange = { protein = it },
                label = { Text("蛋白g") },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                singleLine = true,
                modifier = Modifier.weight(1f)
            )
            OutlinedTextField(
                value = fat,
                onValueChange = { fat = it },
                label = { Text("脂肪g") },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                singleLine = true,
                modifier = Modifier.weight(1f)
            )
        }

        Spacer(Modifier.height(8.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            OutlinedTextField(
                value = fiber,
                onValueChange = { fiber = it },
                label = { Text("膳食纤维g") },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                singleLine = true,
                modifier = Modifier.weight(1f)
            )
            OutlinedTextField(
                value = sodiumMg,
                onValueChange = { sodiumMg = it },
                label = { Text("钠(mg/100g)") },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                singleLine = true,
                modifier = Modifier.weight(1f)
            )
        }

        Spacer(Modifier.height(10.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            MealType.entries.forEach { meal ->
                FilterChip(
                    selected = selectedMealType == meal,
                    onClick = { onSelectMealType(meal) },
                    label = { Text(meal.label, fontSize = 11.sp) }
                )
            }
        }

        Spacer(Modifier.height(10.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            OutlinedButton(
                onClick = { onSaveOnly(buildEdited()) },
                modifier = Modifier.weight(1f).height(46.dp),
                shape = RoundedCornerShape(22.dp)
            ) {
                Text("仅存入食物库", fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
            }
            Button(
                onClick = { onSaveAndLog(buildEdited()) },
                modifier = Modifier.weight(1.2f).height(46.dp),
                shape = RoundedCornerShape(22.dp),
                colors = ButtonDefaults.buttonColors(containerColor = HealthColors.PrimaryGreen)
            ) {
                Text("存库并记入${selectedMealType.label}", fontSize = 13.sp, color = Color.White, fontWeight = FontWeight.Bold)
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun IngredientsResultSection(
    result: IngredientsAnalysisResult,
    onImportExtractedNutrition: () -> Unit
) {
    val gradeColor = when (result.grade) {
        HealthGrade.GREEN -> HealthColors.PrimaryGreen
        HealthGrade.YELLOW -> HealthColors.StatusOrange
        HealthGrade.RED -> HealthColors.StatusRed
    }
    val gradeBg = when (result.grade) {
        HealthGrade.GREEN -> HealthColors.SoftGreenBg
        HealthGrade.YELLOW -> Color(0xFFFFF8E7)
        HealthGrade.RED -> Color(0xFFFFF1F1)
    }

    HealthCard(contentPadding = 14.dp) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(64.dp)
                    .clip(CircleShape)
                    .background(gradeBg),
                contentAlignment = Alignment.Center
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(
                        text = result.healthScore.toString(),
                        fontSize = 22.sp,
                        fontWeight = FontWeight.ExtraBold,
                        color = gradeColor
                    )
                    Text("分", fontSize = 10.sp, color = gradeColor)
                }
            }
            Spacer(Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = if (result.brand.isNotBlank()) "${result.brand} · ${result.productName}" else result.productName,
                    fontSize = 15.sp,
                    fontWeight = FontWeight.Bold,
                    color = HealthColors.TextPrimary
                )
                Spacer(Modifier.height(4.dp))
                Surface(shape = RoundedCornerShape(10.dp), color = gradeBg) {
                    Text(
                        text = result.grade.badgeText,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                        color = gradeColor,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                    )
                }
            }
        }

        if (result.highlights.isNotEmpty()) {
            Spacer(Modifier.height(10.dp))
            Text("配料亮点", fontSize = 12.sp, fontWeight = FontWeight.Bold, color = HealthColors.TextSecondary)
            Spacer(Modifier.height(6.dp))
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                result.highlights.forEach { hl ->
                    Surface(shape = RoundedCornerShape(10.dp), color = HealthColors.SoftGreenBg) {
                        Text(
                            text = "✓ $hl",
                            fontSize = 11.sp,
                            color = HealthColors.PrimaryGreenDeep,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                        )
                    }
                }
            }
        }

        if (result.riskAlerts.isNotEmpty()) {
            Spacer(Modifier.height(12.dp))
            Text("重点风险提示", fontSize = 12.sp, fontWeight = FontWeight.Bold, color = HealthColors.TextSecondary)
            Spacer(Modifier.height(6.dp))
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                result.riskAlerts.forEach { risk ->
                    val riskColor = when (risk.level) {
                        "high" -> HealthColors.StatusRed
                        "medium" -> HealthColors.StatusOrange
                        else -> HealthColors.WaterBlue
                    }
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = riskColor.copy(alpha = 0.08f),
                        border = BorderStroke(1.dp, riskColor.copy(alpha = 0.25f)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(10.dp),
                            verticalAlignment = Alignment.Top
                        ) {
                            Surface(shape = RoundedCornerShape(6.dp), color = riskColor) {
                                Text(
                                    text = risk.tag,
                                    fontSize = 10.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = Color.White,
                                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                )
                            }
                            Spacer(Modifier.width(8.dp))
                            Text(
                                text = risk.detail,
                                fontSize = 12.sp,
                                color = HealthColors.TextPrimary,
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }
                }
            }
        }

        if (result.mainIngredients.isNotEmpty()) {
            Spacer(Modifier.height(12.dp))
            Text("主要配料排序（含量由高到低）", fontSize = 12.sp, fontWeight = FontWeight.Bold, color = HealthColors.TextSecondary)
            Spacer(Modifier.height(6.dp))
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                result.mainIngredients.forEachIndexed { idx, ing ->
                    Surface(shape = RoundedCornerShape(8.dp), color = HealthColors.SegmentedBg) {
                        Text(
                            text = "${idx + 1}. $ing",
                            fontSize = 11.sp,
                            color = HealthColors.TextPrimary,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                        )
                    }
                }
            }
        }

        Spacer(Modifier.height(12.dp))
        Surface(
            shape = RoundedCornerShape(14.dp),
            color = HealthColors.PageBg,
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text("配料总评", fontSize = 12.sp, fontWeight = FontWeight.Bold, color = HealthColors.TextPrimary)
                Text(result.ingredientSummary, fontSize = 12.sp, color = HealthColors.TextSecondary)
                HorizontalDivider(color = HealthColors.SubtleDivider)
                Text("食用建议", fontSize = 12.sp, fontWeight = FontWeight.Bold, color = HealthColors.PrimaryGreenDeep)
                Text(result.advice, fontSize = 12.sp, color = HealthColors.TextPrimary)
            }
        }

        if (result.extractedNutrition != null) {
            Spacer(Modifier.height(12.dp))
            Button(
                onClick = onImportExtractedNutrition,
                modifier = Modifier.fillMaxWidth().height(46.dp),
                shape = RoundedCornerShape(22.dp),
                colors = ButtonDefaults.buttonColors(containerColor = HealthColors.PrimaryGreen)
            ) {
                Icon(AppIcons.Receipt, contentDescription = null, tint = Color.White, modifier = Modifier.size(17.dp))
                Spacer(Modifier.width(6.dp))
                Text("已同步读出营养成分表 · 去建卡入库", color = Color.White, fontWeight = FontWeight.Bold)
            }
        }
    }
}
