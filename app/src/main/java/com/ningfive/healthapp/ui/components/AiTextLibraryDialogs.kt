package com.ningfive.healthapp.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.ningfive.healthapp.data.ai.AiGeneratedExerciseResult
import com.ningfive.healthapp.data.ai.AiGeneratedFoodResult
import com.ningfive.healthapp.data.ai.AiVisionConfig
import com.ningfive.healthapp.data.local.entity.ExerciseCategory
import com.ningfive.healthapp.data.local.entity.ExerciseItemEntity
import com.ningfive.healthapp.data.local.entity.FoodCategory
import com.ningfive.healthapp.data.local.entity.FoodItemEntity
import com.ningfive.healthapp.domain.matcher.CatalogMatcher
import com.ningfive.healthapp.ui.theme.AppIcons
import com.ningfive.healthapp.ui.theme.FormatUtils
import com.ningfive.healthapp.ui.theme.HealthColors
import kotlinx.coroutines.launch

@Composable
fun CustomFoodEditorDialog(
    existing: FoodItemEntity? = null,
    initialAiQuery: String = "",
    existingFoods: List<FoodItemEntity> = emptyList(),
    aiConfig: AiVisionConfig,
    onAnalyzeByText: suspend (String) -> Result<AiGeneratedFoodResult>,
    onUseExistingFood: ((FoodItemEntity) -> Unit)? = null,
    onOpenAiSettings: (() -> Unit)? = null,
    onDismiss: () -> Unit,
    onConfirm: (FoodItemEntity) -> Unit
) {
    val scope = rememberCoroutineScope()
    var aiPrompt by remember(initialAiQuery) { mutableStateOf(initialAiQuery) }
    var isAnalyzing by remember { mutableStateOf(false) }
    var aiNote by remember { mutableStateOf<String?>(null) }
    var aiError by remember { mutableStateOf<String?>(null) }

    var name by remember(existing) { mutableStateOf(existing?.name ?: "") }
    var brand by remember(existing) { mutableStateOf(existing?.brand ?: "") }
    var category by remember(existing) {
        mutableStateOf(existing?.let { FoodCategory.fromName(it.category) } ?: FoodCategory.HOME_DISH)
    }
    var kcal by remember(existing) { mutableStateOf(existing?.let { FormatUtils.fmt1(it.kcalPer100g) } ?: "") }
    var carbs by remember(existing) { mutableStateOf(existing?.let { FormatUtils.fmt1(it.carbsPer100g) } ?: "0") }
    var protein by remember(existing) { mutableStateOf(existing?.let { FormatUtils.fmt1(it.proteinPer100g) } ?: "0") }
    var fat by remember(existing) { mutableStateOf(existing?.let { FormatUtils.fmt1(it.fatPer100g) } ?: "0") }
    var fiber by remember(existing) { mutableStateOf(existing?.let { FormatUtils.fmt1(it.fiberPer100g) } ?: "0") }
    var minerals by remember(existing) { mutableStateOf(existing?.let { FormatUtils.fmt2(it.mineralsPer100g) } ?: "0") }
    var vitamins by remember(existing) { mutableStateOf(existing?.let { FormatUtils.fmt2(it.vitaminsPer100g) } ?: "0") }
    var unitName by remember(existing) { mutableStateOf(existing?.defaultUnitName ?: "份") }
    var gramsPerUnit by remember(existing) { mutableStateOf(existing?.let { FormatUtils.fmt1(it.gramsPerUnit) } ?: "100") }
    var aliases by remember(existing) { mutableStateOf(existing?.aliases ?: "") }
    var ingredientsNote by remember(existing) { mutableStateOf(existing?.ingredientsNote ?: "") }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(
                text = if (existing == null) "新增自定义食物（每100克）" else "编辑自定义食物（每100克）",
                fontWeight = FontWeight.Bold,
                fontSize = 17.sp
            )
        },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                // AI Text Analysis Assistant Box
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = HealthColors.SoftGreenBg,
                    border = BorderStroke(1.dp, HealthColors.PrimaryGreen.copy(alpha = 0.35f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(10.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(
                                    AppIcons.Sparkle,
                                    contentDescription = null,
                                    tint = HealthColors.PrimaryGreenDeep,
                                    modifier = Modifier.size(16.dp)
                                )
                                Spacer(Modifier.width(5.dp))
                                Text(
                                    text = "AI 文字描述自动搜索分析",
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = HealthColors.PrimaryGreenDeep
                                )
                            }
                            Text(
                                text = aiConfig.providerPreset.shortName,
                                fontSize = 10.sp,
                                color = HealthColors.PrimaryGreen
                            )
                        }

                        if (!aiConfig.isConfigured) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(
                                    text = "尚未配置 AI API Key",
                                    fontSize = 11.sp,
                                    color = HealthColors.StatusOrange,
                                    modifier = Modifier.weight(1f)
                                )
                                if (onOpenAiSettings != null) {
                                    Surface(
                                        shape = RoundedCornerShape(10.dp),
                                        color = HealthColors.StatusOrange,
                                        modifier = Modifier
                                            .clip(RoundedCornerShape(10.dp))
                                            .clickable {
                                                onDismiss()
                                                onOpenAiSettings()
                                            }
                                    ) {
                                        Text(
                                            text = "去配置",
                                            fontSize = 11.sp,
                                            color = Color.White,
                                            fontWeight = FontWeight.Bold,
                                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                                        )
                                    }
                                }
                            }
                        } else {
                            OutlinedTextField(
                                value = aiPrompt,
                                onValueChange = {
                                    aiPrompt = it
                                    aiError = null
                                },
                                placeholder = {
                                    Text(
                                        "如：霸王茶姬大杯无糖桂馥兰香 / 山姆原味瑞士卷1块",
                                        fontSize = 11.sp
                                    )
                                },
                                maxLines = 2,
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier.fillMaxWidth()
                            )
                            Button(
                                onClick = {
                                    if (aiPrompt.isBlank() || isAnalyzing) return@Button
                                    isAnalyzing = true
                                    aiError = null
                                    aiNote = null
                                    scope.launch {
                                        val res = onAnalyzeByText(aiPrompt.trim())
                                        isAnalyzing = false
                                        res.fold(
                                            onSuccess = { gen ->
                                                name = gen.name
                                                brand = gen.brand
                                                category = gen.category
                                                kcal = FormatUtils.fmt1(gen.kcalPer100g)
                                                carbs = FormatUtils.fmt1(gen.carbsPer100g)
                                                protein = FormatUtils.fmt1(gen.proteinPer100g)
                                                fat = FormatUtils.fmt1(gen.fatPer100g)
                                                fiber = FormatUtils.fmt1(gen.fiberPer100g)
                                                minerals = FormatUtils.fmt2(gen.mineralsPer100g)
                                                vitamins = FormatUtils.fmt2(gen.vitaminsPer100g)
                                                unitName = gen.defaultUnitName
                                                gramsPerUnit = FormatUtils.fmt1(gen.gramsPerUnit)
                                                aliases = gen.aliases
                                                ingredientsNote = gen.note
                                                aiNote = gen.note.ifBlank { "已完成 6 维营养与份量估算，核对后点击保存即可入库" }
                                            },
                                            onFailure = { err ->
                                                aiError = err.localizedMessage ?: "AI 分析失败，请稍后重试"
                                            }
                                        )
                                    }
                                },
                                enabled = aiPrompt.isNotBlank() && !isAnalyzing,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(38.dp),
                                shape = RoundedCornerShape(12.dp),
                                colors = ButtonDefaults.buttonColors(containerColor = HealthColors.PrimaryGreen)
                            ) {
                                if (isAnalyzing) {
                                    CircularProgressIndicator(
                                        modifier = Modifier.size(14.dp),
                                        strokeWidth = 2.dp,
                                        color = Color.White
                                    )
                                    Spacer(Modifier.width(6.dp))
                                    Text("AI 正在分析营养数据...", fontSize = 12.sp, color = Color.White)
                                } else {
                                    Icon(AppIcons.Sparkle, contentDescription = null, tint = Color.White, modifier = Modifier.size(15.dp))
                                    Spacer(Modifier.width(5.dp))
                                    Text("AI 分析并自动填充表单", fontSize = 12.sp, color = Color.White, fontWeight = FontWeight.Bold)
                                }
                            }
                        }

                        aiNote?.let { note ->
                            Text(
                                text = "✓ $note",
                                fontSize = 11.sp,
                                color = HealthColors.PrimaryGreenDeep,
                                fontWeight = FontWeight.Medium
                            )
                        }
                        aiError?.let { err ->
                            Text(
                                text = err,
                                fontSize = 11.sp,
                                color = HealthColors.StatusRed
                            )
                        }
                    }
                }

                HorizontalDivider(color = HealthColors.SubtleDivider)

                val matchedExistingFood = remember(existing, name, brand, existingFoods) {
                    if (existing != null || existingFoods.isEmpty() || name.trim().length < 2) null
                    else CatalogMatcher.matchFood(name, brand, existingFoods)?.food
                }
                if (matchedExistingFood != null) {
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
                                    text = "${if (matchedExistingFood.isCustom) "自建食物库" else "本地食物库"}已有「${matchedExistingFood.name}」",
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = HealthColors.PrimaryGreenDeep
                                )
                                Text(
                                    text = "${FormatUtils.fmt1(matchedExistingFood.kcalPer100g)}千卡/100g · 可直接选用避免重复建卡",
                                    fontSize = 10.sp,
                                    color = HealthColors.TextSecondary
                                )
                            }
                            if (onUseExistingFood != null) {
                                Spacer(Modifier.width(6.dp))
                                Surface(
                                    shape = RoundedCornerShape(10.dp),
                                    color = HealthColors.PrimaryGreen,
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(10.dp))
                                        .clickable { onUseExistingFood(matchedExistingFood) }
                                ) {
                                    Text(
                                        text = "直接选用",
                                        fontSize = 11.sp,
                                        color = Color.White,
                                        fontWeight = FontWeight.Bold,
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 5.dp)
                                    )
                                }
                            }
                        }
                    }
                }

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
                            aliases = aliases.trim(),
                            ingredientsNote = ingredientsNote.trim(),
                            isCustom = true
                        )
                    )
                },
                colors = ButtonDefaults.buttonColors(containerColor = HealthColors.PrimaryGreen)
            ) {
                Text(if (existing == null) "加入食物库" else "保存修改", color = Color.White, fontWeight = FontWeight.Bold)
            }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("取消") } }
    )
}

@Composable
fun CustomExerciseEditorDialog(
    existing: ExerciseItemEntity? = null,
    initialAiQuery: String = "",
    existingExercises: List<ExerciseItemEntity> = emptyList(),
    aiConfig: AiVisionConfig,
    onAnalyzeByText: suspend (String) -> Result<AiGeneratedExerciseResult>,
    onUseExistingExercise: ((ExerciseItemEntity) -> Unit)? = null,
    onOpenAiSettings: (() -> Unit)? = null,
    onDismiss: () -> Unit,
    onConfirm: (ExerciseItemEntity) -> Unit
) {
    val scope = rememberCoroutineScope()
    var aiPrompt by remember(initialAiQuery) { mutableStateOf(initialAiQuery) }
    var isAnalyzing by remember { mutableStateOf(false) }
    var aiNote by remember { mutableStateOf<String?>(null) }
    var aiError by remember { mutableStateOf<String?>(null) }

    var name by remember(existing) { mutableStateOf(existing?.name ?: "") }
    var metText by remember(existing) { mutableStateOf(existing?.let { FormatUtils.fmt1(it.metValue) } ?: "5.0") }
    var category by remember(existing) {
        mutableStateOf(
            existing?.let { e -> ExerciseCategory.fromName(e.category) } ?: ExerciseCategory.CARDIO
        )
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(
                text = if (existing == null) "新增自定义运动" else "编辑自定义运动",
                fontWeight = FontWeight.Bold,
                fontSize = 17.sp
            )
        },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                // AI Text Analysis Assistant Box
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = HealthColors.WaterSoftBg,
                    border = BorderStroke(1.dp, HealthColors.WaterBlue.copy(alpha = 0.35f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(10.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(
                                    AppIcons.Sparkle,
                                    contentDescription = null,
                                    tint = HealthColors.WaterBlue,
                                    modifier = Modifier.size(16.dp)
                                )
                                Spacer(Modifier.width(5.dp))
                                Text(
                                    text = "AI 文字描述自动评估 MET",
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = HealthColors.WaterBlue
                                )
                            }
                            Text(
                                text = aiConfig.providerPreset.shortName,
                                fontSize = 10.sp,
                                color = HealthColors.WaterBlue
                            )
                        }

                        if (!aiConfig.isConfigured) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(
                                    text = "尚未配置 AI API Key",
                                    fontSize = 11.sp,
                                    color = HealthColors.StatusOrange,
                                    modifier = Modifier.weight(1f)
                                )
                                if (onOpenAiSettings != null) {
                                    Surface(
                                        shape = RoundedCornerShape(10.dp),
                                        color = HealthColors.StatusOrange,
                                        modifier = Modifier
                                            .clip(RoundedCornerShape(10.dp))
                                            .clickable {
                                                onDismiss()
                                                onOpenAiSettings()
                                            }
                                    ) {
                                        Text(
                                            text = "去配置",
                                            fontSize = 11.sp,
                                            color = Color.White,
                                            fontWeight = FontWeight.Bold,
                                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                                        )
                                    }
                                }
                            }
                        } else {
                            OutlinedTextField(
                                value = aiPrompt,
                                onValueChange = {
                                    aiPrompt = it
                                    aiError = null
                                },
                                placeholder = {
                                    Text(
                                        "如：跑步机坡度12速度4.5爬坡 / 羽毛球双打 / 健身环大冒险",
                                        fontSize = 11.sp
                                    )
                                },
                                maxLines = 2,
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier.fillMaxWidth()
                            )
                            Button(
                                onClick = {
                                    if (aiPrompt.isBlank() || isAnalyzing) return@Button
                                    isAnalyzing = true
                                    aiError = null
                                    aiNote = null
                                    scope.launch {
                                        val res = onAnalyzeByText(aiPrompt.trim())
                                        isAnalyzing = false
                                        res.fold(
                                            onSuccess = { gen ->
                                                name = gen.name
                                                category = gen.category
                                                metText = FormatUtils.fmt1(gen.metValue)
                                                aiNote = gen.note.ifBlank { "已完成运动分类与 MET 强度系数评估" }
                                            },
                                            onFailure = { err ->
                                                aiError = err.localizedMessage ?: "AI 分析失败，请稍后重试"
                                            }
                                        )
                                    }
                                },
                                enabled = aiPrompt.isNotBlank() && !isAnalyzing,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(38.dp),
                                shape = RoundedCornerShape(12.dp),
                                colors = ButtonDefaults.buttonColors(containerColor = HealthColors.WaterBlue)
                            ) {
                                if (isAnalyzing) {
                                    CircularProgressIndicator(
                                        modifier = Modifier.size(14.dp),
                                        strokeWidth = 2.dp,
                                        color = Color.White
                                    )
                                    Spacer(Modifier.width(6.dp))
                                    Text("AI 正在评估运动强度...", fontSize = 12.sp, color = Color.White)
                                } else {
                                    Icon(AppIcons.Sparkle, contentDescription = null, tint = Color.White, modifier = Modifier.size(15.dp))
                                    Spacer(Modifier.width(5.dp))
                                    Text("AI 分析并自动填充表单", fontSize = 12.sp, color = Color.White, fontWeight = FontWeight.Bold)
                                }
                            }
                        }

                        aiNote?.let { note ->
                            Text(
                                text = "✓ $note",
                                fontSize = 11.sp,
                                color = HealthColors.WaterBlue,
                                fontWeight = FontWeight.Medium
                            )
                        }
                        aiError?.let { err ->
                            Text(
                                text = err,
                                fontSize = 11.sp,
                                color = HealthColors.StatusRed
                            )
                        }
                    }
                }

                HorizontalDivider(color = HealthColors.SubtleDivider)

                val matchedExistingEx = remember(existing, name, existingExercises) {
                    if (existing != null || existingExercises.isEmpty() || name.trim().length < 2) null
                    else CatalogMatcher.matchExercise(name, existingExercises)?.exercise
                }
                if (matchedExistingEx != null) {
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = HealthColors.WaterSoftBg,
                        border = BorderStroke(1.dp, HealthColors.WaterBlue.copy(alpha = 0.35f)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "${if (matchedExistingEx.isCustom) "自建运动库" else "本地运动库"}已有「${matchedExistingEx.name}」",
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = HealthColors.WaterBlue
                                )
                                Text(
                                    text = "MET ${FormatUtils.fmt1(matchedExistingEx.metValue)} · 可直接选用避免重复建卡",
                                    fontSize = 10.sp,
                                    color = HealthColors.TextSecondary
                                )
                            }
                            if (onUseExistingExercise != null) {
                                Spacer(Modifier.width(6.dp))
                                Surface(
                                    shape = RoundedCornerShape(10.dp),
                                    color = HealthColors.WaterBlue,
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(10.dp))
                                        .clickable { onUseExistingExercise(matchedExistingEx) }
                                ) {
                                    Text(
                                        text = "直接选用",
                                        fontSize = 11.sp,
                                        color = Color.White,
                                        fontWeight = FontWeight.Bold,
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 5.dp)
                                    )
                                }
                            }
                        }
                    }
                }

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
                    val met = metText.toFloatOrNull()?.coerceIn(1f, 22f) ?: 5f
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
                Text(if (existing == null) "加入运动库" else "保存修改", color = Color.White, fontWeight = FontWeight.Bold)
            }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("取消") } }
    )
}
