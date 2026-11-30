package com.ningfive.healthapp.ui.screen.profile

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.ningfive.healthapp.data.local.entity.ExerciseCategory
import com.ningfive.healthapp.data.local.entity.ExerciseItemEntity
import com.ningfive.healthapp.data.local.entity.FoodCategory
import com.ningfive.healthapp.data.local.entity.FoodItemEntity
import com.ningfive.healthapp.ui.theme.AppIcons
import com.ningfive.healthapp.ui.theme.FormatUtils
import com.ningfive.healthapp.ui.theme.HealthColors

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CustomLibrarySheet(
    customFoods: List<FoodItemEntity>,
    customExercises: List<ExerciseItemEntity>,
    onSaveFood: (FoodItemEntity) -> Unit,
    onDeleteFood: (FoodItemEntity) -> Unit,
    onSaveExercise: (ExerciseItemEntity) -> Unit,
    onDeleteExercise: (ExerciseItemEntity) -> Unit,
    onDismiss: () -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var activeTab by remember { mutableIntStateOf(0) } // 0 = foods, 1 = exercises
    var editingFood by remember { mutableStateOf<FoodItemEntity?>(null) }
    var showCreateFood by remember { mutableStateOf(false) }
    var editingExercise by remember { mutableStateOf<ExerciseItemEntity?>(null) }
    var showCreateExercise by remember { mutableStateOf(false) }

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
                Column {
                    Text(
                        text = "自定义食物与运动库",
                        fontSize = 18.sp,
                        fontWeight = FontWeight.Bold,
                        color = HealthColors.TextPrimary
                    )
                    Text(
                        text = "点击任意条目即可再次编辑修改或新建",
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
                                text = if (activeTab == 0) "新建食物" else "新建运动",
                                fontSize = 12.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = if (activeTab == 0) HealthColors.PrimaryGreenDeep else HealthColors.WaterBlue
                            )
                        }
                    }
                    Spacer(Modifier.width(4.dp))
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
                        subtitle = "可在此新建专属食物，或在首页使用 AI 拍营养成分表一键建卡",
                        actionLabel = "+ 立即新建食物",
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
                                            onClick = { onDeleteFood(food) },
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
                        subtitle = "可在此新建专属训练项目并自定义 MET 耗卡系数",
                        actionLabel = "+ 立即新建运动",
                        accentColor = HealthColors.WaterBlue,
                        onAction = { showCreateExercise = true }
                    )
                } else {
                    LazyColumn(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        items(customExercises, key = { it.id }) { ex ->
                            val catLabel = ExerciseCategory.entries.firstOrNull { it.name == ex.category }?.label ?: ex.category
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
                                            onClick = { onDeleteExercise(ex) },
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
        EditCustomFoodDialog(
            existing = editingFood,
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
        EditCustomExerciseDialog(
            existing = editingExercise,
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
            Icon(AppIcons.Edit, contentDescription = null, tint = accentColor, modifier = Modifier.size(26.dp))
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

@Composable
private fun EditCustomFoodDialog(
    existing: FoodItemEntity?,
    onDismiss: () -> Unit,
    onConfirm: (FoodItemEntity) -> Unit
) {
    var name by remember(existing) { mutableStateOf(existing?.name ?: "") }
    var brand by remember(existing) { mutableStateOf(existing?.brand ?: "") }
    var category by remember(existing) { mutableStateOf(existing?.let { FoodCategory.fromName(it.category) } ?: FoodCategory.HOME_DISH) }
    var kcal by remember(existing) { mutableStateOf(existing?.let { FormatUtils.fmt1(it.kcalPer100g) } ?: "") }
    var carbs by remember(existing) { mutableStateOf(existing?.let { FormatUtils.fmt1(it.carbsPer100g) } ?: "0") }
    var protein by remember(existing) { mutableStateOf(existing?.let { FormatUtils.fmt1(it.proteinPer100g) } ?: "0") }
    var fat by remember(existing) { mutableStateOf(existing?.let { FormatUtils.fmt1(it.fatPer100g) } ?: "0") }
    var fiber by remember(existing) { mutableStateOf(existing?.let { FormatUtils.fmt1(it.fiberPer100g) } ?: "0") }
    var minerals by remember(existing) { mutableStateOf(existing?.let { FormatUtils.fmt2(it.mineralsPer100g) } ?: "0") }
    var vitamins by remember(existing) { mutableStateOf(existing?.let { FormatUtils.fmt2(it.vitaminsPer100g) } ?: "0") }
    var unitName by remember(existing) { mutableStateOf(existing?.defaultUnitName ?: "份") }
    var gramsPerUnit by remember(existing) { mutableStateOf(existing?.let { FormatUtils.fmt1(it.gramsPerUnit) } ?: "100") }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(
                text = if (existing == null) "新建自定义食物（每100克）" else "编辑自定义食物（每100克）",
                fontWeight = FontWeight.Bold,
                fontSize = 17.sp
            )
        },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    OutlinedTextField(
                        value = name,
                        onValueChange = { name = it },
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
                OutlinedTextField(
                    value = kcal,
                    onValueChange = { kcal = it },
                    label = { Text("热量 (千卡/100g)") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    OutlinedTextField(value = carbs, onValueChange = { carbs = it }, label = { Text("碳水g") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal), modifier = Modifier.weight(1f), singleLine = true)
                    OutlinedTextField(value = protein, onValueChange = { protein = it }, label = { Text("蛋白g") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal), modifier = Modifier.weight(1f), singleLine = true)
                    OutlinedTextField(value = fat, onValueChange = { fat = it }, label = { Text("脂肪g") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal), modifier = Modifier.weight(1f), singleLine = true)
                }
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    OutlinedTextField(value = fiber, onValueChange = { fiber = it }, label = { Text("纤维g") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal), modifier = Modifier.weight(1f), singleLine = true)
                    OutlinedTextField(value = minerals, onValueChange = { minerals = it }, label = { Text("矿物质g") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal), modifier = Modifier.weight(1f), singleLine = true)
                    OutlinedTextField(value = vitamins, onValueChange = { vitamins = it }, label = { Text("维生素g") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal), modifier = Modifier.weight(1f), singleLine = true)
                }
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    OutlinedTextField(value = unitName, onValueChange = { unitName = it }, label = { Text("常用单位(碗/份)") }, modifier = Modifier.weight(1f), singleLine = true)
                    OutlinedTextField(value = gramsPerUnit, onValueChange = { gramsPerUnit = it }, label = { Text("每单位克数") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal), modifier = Modifier.weight(1f), singleLine = true)
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val k = kcal.toFloatOrNull() ?: return@Button
                    if (name.isBlank()) return@Button
                    val base = existing ?: FoodItemEntity(
                        name = name.trim(),
                        category = category.name,
                        kcalPer100g = k,
                        carbsPer100g = 0f,
                        proteinPer100g = 0f,
                        fatPer100g = 0f,
                        isCustom = true
                    )
                    onConfirm(
                        base.copy(
                            name = name.trim(),
                            brand = brand.trim(),
                            category = category.name,
                            kcalPer100g = k.coerceAtLeast(0f),
                            carbsPer100g = carbs.toFloatOrNull()?.coerceAtLeast(0f) ?: 0f,
                            proteinPer100g = protein.toFloatOrNull()?.coerceAtLeast(0f) ?: 0f,
                            fatPer100g = fat.toFloatOrNull()?.coerceAtLeast(0f) ?: 0f,
                            fiberPer100g = fiber.toFloatOrNull()?.coerceAtLeast(0f) ?: 0f,
                            mineralsPer100g = minerals.toFloatOrNull()?.coerceAtLeast(0f) ?: 0f,
                            vitaminsPer100g = vitamins.toFloatOrNull()?.coerceAtLeast(0f) ?: 0f,
                            defaultUnitName = unitName.trim().ifBlank { "份" },
                            gramsPerUnit = gramsPerUnit.toFloatOrNull()?.coerceAtLeast(1f) ?: 100f,
                            isCustom = true
                        )
                    )
                },
                colors = ButtonDefaults.buttonColors(containerColor = HealthColors.PrimaryGreen)
            ) {
                Text(if (existing == null) "创建" else "保存修改", color = Color.White, fontWeight = FontWeight.Bold)
            }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("取消") } }
    )
}

@Composable
private fun EditCustomExerciseDialog(
    existing: ExerciseItemEntity?,
    onDismiss: () -> Unit,
    onConfirm: (ExerciseItemEntity) -> Unit
) {
    var name by remember(existing) { mutableStateOf(existing?.name ?: "") }
    var metText by remember(existing) { mutableStateOf(existing?.let { FormatUtils.fmt1(it.metValue) } ?: "5.0") }
    var category by remember(existing) {
        mutableStateOf(
            existing?.let { e -> ExerciseCategory.entries.firstOrNull { it.name == e.category } }
                ?: ExerciseCategory.CARDIO
        )
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(
                text = if (existing == null) "新建自定义运动" else "编辑自定义运动",
                fontWeight = FontWeight.Bold,
                fontSize = 17.sp
            )
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text("运动名称") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = metText,
                    onValueChange = { metText = it },
                    label = { Text("强度 MET 值（如 5.0）") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    ExerciseCategory.entries.forEach { cat ->
                        FilterChip(
                            selected = category == cat,
                            onClick = { category = cat },
                            label = { Text(cat.label, fontSize = 11.sp) }
                        )
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    if (name.isBlank()) return@Button
                    val met = metText.toFloatOrNull()?.coerceIn(1f, 25f) ?: 5f
                    val base = existing ?: ExerciseItemEntity(
                        name = name.trim(),
                        category = category.name,
                        metValue = met,
                        isCustom = true
                    )
                    onConfirm(
                        base.copy(
                            name = name.trim(),
                            category = category.name,
                            metValue = met,
                            isCustom = true
                        )
                    )
                },
                colors = ButtonDefaults.buttonColors(containerColor = HealthColors.WaterBlue)
            ) {
                Text(if (existing == null) "创建" else "保存修改", color = Color.White, fontWeight = FontWeight.Bold)
            }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("取消") } }
    )
}
