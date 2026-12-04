package com.ningfive.healthapp.ui.screen.profile

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.ningfive.healthapp.data.ai.AiGeneratedExerciseResult
import com.ningfive.healthapp.data.ai.AiGeneratedFoodResult
import com.ningfive.healthapp.data.ai.AiVisionConfig
import com.ningfive.healthapp.data.local.entity.ExerciseCategory
import com.ningfive.healthapp.data.local.entity.ExerciseItemEntity
import com.ningfive.healthapp.data.local.entity.FoodCategory
import com.ningfive.healthapp.data.local.entity.FoodItemEntity
import com.ningfive.healthapp.ui.components.CustomExerciseEditorDialog
import com.ningfive.healthapp.ui.components.CustomFoodEditorDialog
import com.ningfive.healthapp.ui.theme.AppIcons
import com.ningfive.healthapp.ui.theme.FormatUtils
import com.ningfive.healthapp.ui.theme.HealthColors
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CustomLibrarySheet(
    allFoods: List<FoodItemEntity> = emptyList(),
    allExercises: List<ExerciseItemEntity> = emptyList(),
    customFoods: List<FoodItemEntity>,
    customExercises: List<ExerciseItemEntity>,
    aiConfig: AiVisionConfig,
    onAnalyzeFoodByText: suspend (String) -> Result<AiGeneratedFoodResult>,
    onAnalyzeExerciseByText: suspend (String) -> Result<AiGeneratedExerciseResult>,
    onOpenAiSettings: () -> Unit,
    onSaveFood: (FoodItemEntity) -> Unit,
    onCountFoodLogRefs: suspend (Long) -> Int = { 0 },
    onDeleteFood: (FoodItemEntity) -> Unit,
    onSaveExercise: (ExerciseItemEntity) -> Unit,
    onCountExerciseLogRefs: suspend (Long) -> Int = { 0 },
    onDeleteExercise: (ExerciseItemEntity) -> Unit,
    onDismiss: () -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val scope = rememberCoroutineScope()
    var activeTab by remember { mutableIntStateOf(0) } // 0 = foods, 1 = exercises
    var editingFood by remember { mutableStateOf<FoodItemEntity?>(null) }
    var showCreateFood by remember { mutableStateOf(false) }
    var editingExercise by remember { mutableStateOf<ExerciseItemEntity?>(null) }
    var showCreateExercise by remember { mutableStateOf(false) }
    var pendingDeleteFood by remember { mutableStateOf<Pair<FoodItemEntity, Int>?>(null) }
    var pendingDeleteExercise by remember { mutableStateOf<Pair<ExerciseItemEntity, Int>?>(null) }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = HealthColors.PageBg,
        shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .fillMaxHeight(0.86f)
                .navigationBarsPadding()
                .padding(horizontal = 16.dp)
        ) {
            // Header
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "自定义食物与运动库",
                        fontSize = 18.sp,
                        fontWeight = FontWeight.Bold,
                        color = HealthColors.TextPrimary
                    )
                    Text(
                        text = "支持手动新建/再次编辑，或用 AI 文字描述自动分析填表",
                        fontSize = 11.sp,
                        color = HealthColors.TextMuted
                    )
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = if (activeTab == 0) HealthColors.SoftGreenBg else HealthColors.WaterSoftBg,
                        modifier = Modifier
                            .clip(RoundedCornerShape(14.dp))
                            .clickable {
                                if (activeTab == 0) showCreateFood = true else showCreateExercise = true
                            }
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                Icons.Rounded.Add,
                                contentDescription = null,
                                tint = if (activeTab == 0) HealthColors.PrimaryGreenDeep else HealthColors.WaterBlue,
                                modifier = Modifier.size(15.dp)
                            )
                            Spacer(Modifier.width(2.dp))
                            Text(
                                text = if (activeTab == 0) "AI/新建食物" else "AI/新建运动",
                                fontSize = 12.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = if (activeTab == 0) HealthColors.PrimaryGreenDeep else HealthColors.WaterBlue
                            )
                        }
                    }
                    Spacer(Modifier.width(2.dp))
                    IconButton(onClick = onDismiss) {
                        Icon(Icons.Rounded.Close, contentDescription = "关闭")
                    }
                }
            }

            Spacer(Modifier.height(10.dp))

            // 2-Tab Segmented Switcher
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = HealthColors.SegmentedBg,
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier.padding(4.dp),
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    val tabs = listOf(
                        "自定义食物 (${customFoods.size})",
                        "自定义运动 (${customExercises.size})"
                    )
                    tabs.forEachIndexed { idx, label ->
                        val selected = activeTab == idx
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = if (selected) Color.White else Color.Transparent,
                            shadowElevation = if (selected) 1.dp else 0.dp,
                            modifier = Modifier
                                .weight(1f)
                                .clip(RoundedCornerShape(12.dp))
                                .clickable { activeTab = idx }
                        ) {
                            Box(
                                modifier = Modifier.padding(vertical = 9.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = label,
                                    fontSize = 13.sp,
                                    fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                                    color = if (selected) {
                                        if (idx == 0) HealthColors.PrimaryGreenDeep else HealthColors.WaterBlue
                                    } else {
                                        HealthColors.TextSecondary
                                    }
                                )
                            }
                        }
                    }
                }
            }

            Spacer(Modifier.height(12.dp))

            if (activeTab == 0) {
                if (customFoods.isEmpty()) {
                    CustomLibraryEmptyState(
                        title = "暂无自定义食物",
                        subtitle = "可直接输入文字描述让 AI 自动分析营养并建卡，或手动新建",
                        actionLabel = "AI 文字建卡 / 新建食物",
                        accentColor = HealthColors.PrimaryGreen,
                        onAction = { showCreateFood = true }
                    )
                } else {
                    LazyColumn(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        items(customFoods, key = { it.id }) { food ->
                            val catLabel = FoodCategory.fromName(food.category).label
                            Surface(
                                shape = RoundedCornerShape(16.dp),
                                color = Color.White,
                                border = BorderStroke(1.dp, HealthColors.CardBorder),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(16.dp))
                                    .clickable { editingFood = food }
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 14.dp, vertical = 12.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Row(verticalAlignment = Alignment.CenterVertically) {
                                            Text(
                                                text = food.name,
                                                fontSize = 15.sp,
                                                fontWeight = FontWeight.SemiBold,
                                                color = HealthColors.TextPrimary,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis,
                                                modifier = Modifier.weight(1f, fill = false)
                                            )
                                            if (food.brand.isNotBlank()) {
                                                Spacer(Modifier.width(6.dp))
                                                Surface(shape = RoundedCornerShape(6.dp), color = HealthColors.WaterSoftBg) {
                                                    Text(
                                                        text = food.brand,
                                                        fontSize = 10.sp,
                                                        maxLines = 1,
                                                        softWrap = false,
                                                        color = HealthColors.WaterBlue,
                                                        modifier = Modifier.padding(horizontal = 5.dp, vertical = 1.dp)
                                                    )
                                                }
                                            }
                                            Spacer(Modifier.width(5.dp))
                                            Surface(shape = RoundedCornerShape(6.dp), color = HealthColors.SoftGreenBg) {
                                                Text(
                                                    text = catLabel,
                                                    fontSize = 10.sp,
                                                    maxLines = 1,
                                                    softWrap = false,
                                                    color = HealthColors.PrimaryGreenDeep,
                                                    modifier = Modifier.padding(horizontal = 5.dp, vertical = 1.dp)
                                                )
                                            }
                                        }
                                        Spacer(Modifier.height(4.dp))
                                        Text(
                                            text = "${FormatUtils.fmt1(food.kcalPer100g)}千卡/100g · 碳${FormatUtils.fmt1(food.carbsPer100g)} 蛋${FormatUtils.fmt1(food.proteinPer100g)} 脂${FormatUtils.fmt1(food.fatPer100g)} · 1${food.defaultUnitName}(${FormatUtils.fmt1(food.gramsPerUnit)}g)",
                                            fontSize = 11.sp,
                                            color = HealthColors.TextSecondary,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                    Spacer(Modifier.width(6.dp))
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        IconButton(
                                            onClick = { editingFood = food },
                                            modifier = Modifier.size(34.dp)
                                        ) {
                                            Icon(
                                                AppIcons.Edit,
                                                contentDescription = "编辑食物",
                                                tint = HealthColors.PrimaryGreenDeep,
                                                modifier = Modifier.size(18.dp)
                                            )
                                        }
                                        IconButton(
                                            onClick = {
                                                scope.launch {
                                                    val refs = onCountFoodLogRefs(food.id)
                                                    if (refs > 0) {
                                                        pendingDeleteFood = food to refs
                                                    } else {
                                                        onDeleteFood(food)
                                                    }
                                                }
                                            },
                                            modifier = Modifier.size(34.dp)
                                        ) {
                                            Icon(
                                                AppIcons.DeleteOutline,
                                                contentDescription = "删除食物",
                                                tint = HealthColors.TextMuted,
                                                modifier = Modifier.size(18.dp)
                                            )
                                        }
                                    }
                                }
                            }
                        }
                        item { Spacer(Modifier.height(12.dp)) }
                    }
                }
            } else {
                if (customExercises.isEmpty()) {
                    CustomLibraryEmptyState(
                        title = "暂无自定义运动",
                        subtitle = "可直接文字描述运动内容与强度，让 AI 自动评估 MET 系数加入运动库",
                        actionLabel = "AI 文字建运动 / 手动新建",
                        accentColor = HealthColors.WaterBlue,
                        onAction = { showCreateExercise = true }
                    )
                } else {
                    LazyColumn(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        items(customExercises, key = { it.id }) { ex ->
                            val catLabel = ExerciseCategory.fromName(ex.category).label
                            Surface(
                                shape = RoundedCornerShape(16.dp),
                                color = Color.White,
                                border = BorderStroke(1.dp, HealthColors.CardBorder),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(16.dp))
                                    .clickable { editingExercise = ex }
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 14.dp, vertical = 12.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Row(verticalAlignment = Alignment.CenterVertically) {
                                            Text(
                                                text = ex.name,
                                                fontSize = 15.sp,
                                                fontWeight = FontWeight.SemiBold,
                                                color = HealthColors.TextPrimary,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis,
                                                modifier = Modifier.weight(1f, fill = false)
                                            )
                                            Spacer(Modifier.width(6.dp))
                                            Surface(shape = RoundedCornerShape(6.dp), color = HealthColors.WaterSoftBg) {
                                                Text(
                                                    text = catLabel,
                                                    fontSize = 10.sp,
                                                    maxLines = 1,
                                                    softWrap = false,
                                                    color = HealthColors.WaterBlue,
                                                    modifier = Modifier.padding(horizontal = 5.dp, vertical = 1.dp)
                                                )
                                            }
                                        }
                                        Spacer(Modifier.height(4.dp))
                                        Text(
                                            text = "强度系数 MET ${FormatUtils.fmt1(ex.metValue)}",
                                            fontSize = 11.sp,
                                            color = HealthColors.TextSecondary
                                        )
                                    }
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        IconButton(
                                            onClick = { editingExercise = ex },
                                            modifier = Modifier.size(34.dp)
                                        ) {
                                            Icon(
                                                AppIcons.Edit,
                                                contentDescription = "编辑运动",
                                                tint = HealthColors.WaterBlue,
                                                modifier = Modifier.size(18.dp)
                                            )
                                        }
                                        IconButton(
                                            onClick = {
                                                scope.launch {
                                                    val refs = onCountExerciseLogRefs(ex.id)
                                                    if (refs > 0) {
                                                        pendingDeleteExercise = ex to refs
                                                    } else {
                                                        onDeleteExercise(ex)
                                                    }
                                                }
                                            },
                                            modifier = Modifier.size(34.dp)
                                        ) {
                                            Icon(
                                                AppIcons.DeleteOutline,
                                                contentDescription = "删除运动",
                                                tint = HealthColors.TextMuted,
                                                modifier = Modifier.size(18.dp)
                                            )
                                        }
                                    }
                                }
                            }
                        }
                        item { Spacer(Modifier.height(12.dp)) }
                    }
                }
            }
        }
    }

    if (showCreateFood || editingFood != null) {
        CustomFoodEditorDialog(
            existing = editingFood,
            existingFoods = allFoods,
            aiConfig = aiConfig,
            onAnalyzeByText = onAnalyzeFoodByText,
            onOpenAiSettings = onOpenAiSettings,
            onDismiss = {
                showCreateFood = false
                editingFood = null
            },
            onConfirm = { updated ->
                onSaveFood(updated)
                showCreateFood = false
                editingFood = null
            }
        )
    }

    if (showCreateExercise || editingExercise != null) {
        CustomExerciseEditorDialog(
            existing = editingExercise,
            existingExercises = allExercises,
            aiConfig = aiConfig,
            onAnalyzeByText = onAnalyzeExerciseByText,
            onOpenAiSettings = onOpenAiSettings,
            onDismiss = {
                showCreateExercise = false
                editingExercise = null
            },
            onConfirm = { updated ->
                onSaveExercise(updated)
                showCreateExercise = false
                editingExercise = null
            }
        )
    }

    pendingDeleteFood?.let { (food, refCount) ->
        AlertDialog(
            onDismissRequest = { pendingDeleteFood = null },
            title = { Text("删除自建食物「${food.name}」？", fontWeight = FontWeight.Bold, fontSize = 16.sp) },
            text = {
                Text(
                    text = "该食物已被 $refCount 条餐次饮食记录使用。为保证餐次列表中不存在库外食物，删除后会同步移除这 $refCount 条关联饮食记录。如想保留历史记录，请点击取消。",
                    fontSize = 13.sp,
                    color = HealthColors.TextSecondary
                )
            },
            confirmButton = {
                Button(
                    onClick = { pendingDeleteFood = null },
                    colors = ButtonDefaults.buttonColors(containerColor = HealthColors.PrimaryGreen)
                ) { Text("取消保留", color = Color.White, fontWeight = FontWeight.Bold) }
            },
            dismissButton = {
                TextButton(
                    onClick = {
                        onDeleteFood(food)
                        pendingDeleteFood = null
                    }
                ) { Text("仍删除并清除关联记录", color = HealthColors.StatusRed, fontWeight = FontWeight.SemiBold) }
            }
        )
    }

    pendingDeleteExercise?.let { (ex, refCount) ->
        AlertDialog(
            onDismissRequest = { pendingDeleteExercise = null },
            title = { Text("删除自建运动「${ex.name}」？", fontWeight = FontWeight.Bold, fontSize = 16.sp) },
            text = {
                Text(
                    text = "该运动已被 $refCount 条运动记录使用。为保证运动列表中不存在库外项目，删除后会同步移除这 $refCount 条关联运动记录。如想保留历史记录，请点击取消。",
                    fontSize = 13.sp,
                    color = HealthColors.TextSecondary
                )
            },
            confirmButton = {
                Button(
                    onClick = { pendingDeleteExercise = null },
                    colors = ButtonDefaults.buttonColors(containerColor = HealthColors.WaterBlue)
                ) { Text("取消保留", color = Color.White, fontWeight = FontWeight.Bold) }
            },
            dismissButton = {
                TextButton(
                    onClick = {
                        onDeleteExercise(ex)
                        pendingDeleteExercise = null
                    }
                ) { Text("仍删除并清除关联记录", color = HealthColors.StatusRed, fontWeight = FontWeight.SemiBold) }
            }
        )
    }
}

@Composable
private fun CustomLibraryEmptyState(
    title: String,
    subtitle: String,
    actionLabel: String,
    accentColor: Color,
    onAction: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 48.dp, horizontal = 24.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Box(
            modifier = Modifier
                .size(56.dp)
                .clip(CircleShape)
                .background(accentColor.copy(alpha = 0.12f)),
            contentAlignment = Alignment.Center
        ) {
            Icon(AppIcons.Sparkle, contentDescription = null, tint = accentColor, modifier = Modifier.size(26.dp))
        }
        Spacer(Modifier.height(12.dp))
        Text(title, fontSize = 15.sp, fontWeight = FontWeight.Bold, color = HealthColors.TextPrimary)
        Spacer(Modifier.height(4.dp))
        Text(subtitle, fontSize = 12.sp, color = HealthColors.TextMuted, textAlign = androidx.compose.ui.text.style.TextAlign.Center)
        Spacer(Modifier.height(16.dp))
        Button(
            onClick = onAction,
            shape = RoundedCornerShape(20.dp),
            colors = ButtonDefaults.buttonColors(containerColor = accentColor)
        ) {
            Text(actionLabel, color = Color.White, fontWeight = FontWeight.SemiBold, fontSize = 13.sp)
        }
    }
}
