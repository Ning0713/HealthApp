package com.ningfive.healthapp.ui.screen.diary

import com.ningfive.healthapp.ui.theme.AppIcons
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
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
import androidx.compose.runtime.rememberCoroutineScope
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
import com.ningfive.healthapp.data.ai.AiGeneratedExerciseResult
import com.ningfive.healthapp.data.ai.AiGeneratedFoodResult
import com.ningfive.healthapp.data.ai.AiVisionConfig
import com.ningfive.healthapp.data.local.entity.DrinkType
import com.ningfive.healthapp.data.local.entity.ExerciseCategory
import com.ningfive.healthapp.data.local.entity.ExerciseItemEntity
import com.ningfive.healthapp.data.local.entity.FoodCategory
import com.ningfive.healthapp.data.local.entity.FoodItemEntity
import com.ningfive.healthapp.data.local.entity.MealType
import com.ningfive.healthapp.data.local.entity.WaterLogEntity
import com.ningfive.healthapp.domain.calculator.ExerciseAndFastingCalculator
import com.ningfive.healthapp.domain.matcher.CatalogMatcher
import com.ningfive.healthapp.domain.model.NutritionItemBreakdown
import com.ningfive.healthapp.ui.components.CustomExerciseEditorDialog
import com.ningfive.healthapp.ui.components.CustomFoodEditorDialog
import com.ningfive.healthapp.ui.components.FavoriteStarButton
import com.ningfive.healthapp.ui.components.FoodPortionSheet
import com.ningfive.healthapp.ui.components.NutritionStructureCard
import com.ningfive.healthapp.ui.theme.FormatUtils
import com.ningfive.healthapp.ui.theme.HealthColors
import kotlinx.coroutines.launch
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import kotlin.math.roundToInt

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun FoodPickerSheet(
    foods: List<FoodItemEntity>,
    selectedDate: LocalDate,
    mealType: MealType,
    aiConfig: AiVisionConfig = AiVisionConfig(),
    onAnalyzeFoodByText: suspend (String) -> Result<AiGeneratedFoodResult> = { Result.failure(IllegalStateException("未配置 AI")) },
    onOpenAiSettings: () -> Unit = {},
    onOpenAiLabelScan: () -> Unit = {},
    onToggleFavorite: (FoodItemEntity) -> Unit,
    onAddFromCatalog: (LocalDate, MealType, FoodItemEntity, String, Float, Float) -> Unit,
    onAddQuickCustomAndLog: (LocalDate, MealType, FoodItemEntity, Float) -> Unit,
    onSaveCustomFood: suspend (FoodItemEntity) -> FoodItemEntity,
    onDismiss: () -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val scope = rememberCoroutineScope()
    var query by remember { mutableStateOf("") }
    var selectedFilter by remember { mutableStateOf("ALL") }
    var pickedFoodId by remember { mutableStateOf<Long?>(null) }
    var showQuickManual by remember { mutableStateOf(false) }
    var showCreateCustom by remember { mutableStateOf(false) }
    var aiPrefillQuery by remember { mutableStateOf("") }

    val pickedFood = remember(foods, pickedFoodId) {
        pickedFoodId?.let { id -> foods.firstOrNull { it.id == id } }
    }

    val filteredFoods = remember(foods, query, selectedFilter) {
        foods.filter { f ->
            val matchQuery = f.matchesQuery(query)
            val matchCat = when (selectedFilter) {
                "ALL" -> true
                "FAV" -> f.isFavorite
                "CUSTOM" -> f.isCustom
                else -> f.category == selectedFilter
            }
            matchQuery && matchCat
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
                .fillMaxHeight(0.90f)
                .navigationBarsPadding()
                .padding(horizontal = 16.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column {
                    Text(
                        text = "添加${mealType.label}食物",
                        fontSize = 18.sp,
                        fontWeight = FontWeight.Bold,
                        color = HealthColors.TextPrimary
                    )
                    Text(
                        text = "本地库 ${foods.size} 项 · 支持品牌与别名搜索",
                        fontSize = 11.sp,
                        color = HealthColors.TextMuted
                    )
                }
                IconButton(onClick = onDismiss) {
                    Icon(Icons.Rounded.Close, contentDescription = "关闭")
                }
            }

            Spacer(Modifier.height(6.dp))

            // Quick utility chips row: AI Scan Label / Quick Calorie / Create Custom
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = HealthColors.SoftGreenBg,
                    border = BorderStroke(1.dp, HealthColors.PrimaryGreen.copy(alpha = 0.4f)),
                    modifier = Modifier
                        .height(32.dp)
                        .clip(RoundedCornerShape(16.dp))
                        .clickable { onOpenAiLabelScan() }
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 11.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(AppIcons.PhotoCamera, contentDescription = null, tint = HealthColors.PrimaryGreenDeep, modifier = Modifier.size(14.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("AI 识图建卡", fontSize = 12.sp, fontWeight = FontWeight.SemiBold, color = HealthColors.PrimaryGreenDeep)
                    }
                }
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = Color(0xFFF3F0FF),
                    border = BorderStroke(1.dp, HealthColors.NutriMineralPurple.copy(alpha = 0.4f)),
                    modifier = Modifier
                        .height(32.dp)
                        .clip(RoundedCornerShape(16.dp))
                        .clickable {
                            aiPrefillQuery = query.trim()
                            showCreateCustom = true
                        }
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 11.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(AppIcons.Sparkle, contentDescription = null, tint = HealthColors.NutriMineralPurple, modifier = Modifier.size(14.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("AI 文字建卡", fontSize = 12.sp, fontWeight = FontWeight.SemiBold, color = HealthColors.NutriMineralPurple)
                    }
                }
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = Color.White,
                    border = BorderStroke(1.dp, HealthColors.CardBorder),
                    modifier = Modifier
                        .height(32.dp)
                        .clip(RoundedCornerShape(16.dp))
                        .clickable { showQuickManual = true }
                ) {
                    Box(
                        modifier = Modifier.padding(horizontal = 11.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text("快捷记热量", fontSize = 12.sp, color = HealthColors.TextPrimary)
                    }
                }
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = Color.White,
                    border = BorderStroke(1.dp, HealthColors.CardBorder),
                    modifier = Modifier
                        .height(32.dp)
                        .clip(RoundedCornerShape(16.dp))
                        .clickable {
                            aiPrefillQuery = ""
                            showCreateCustom = true
                        }
                ) {
                    Box(
                        modifier = Modifier.padding(horizontal = 11.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text("+ 自定义食物", fontSize = 12.sp, color = HealthColors.PrimaryGreenDeep, fontWeight = FontWeight.Medium)
                    }
                }
            }

            Spacer(Modifier.height(8.dp))

            OutlinedTextField(
                value = query,
                onValueChange = { query = it },
                placeholder = { Text("搜食物/品牌（麦当劳、塔斯汀、萨莉亚、米村、泡面…）", fontSize = 13.sp) },
                leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null) },
                trailingIcon = {
                    if (query.isNotEmpty()) {
                        IconButton(onClick = { query = "" }) {
                            Icon(Icons.Rounded.Close, contentDescription = "清空", modifier = Modifier.size(18.dp))
                        }
                    }
                },
                singleLine = true,
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier.fillMaxWidth()
            )

            Spacer(Modifier.height(8.dp))

            // Category chips (all 12 categories + ALL/FAV/CUSTOM)
            val filters = buildList {
                add("ALL" to "全部")
                add("FAV" to "收藏")
                add("CUSTOM" to "自建")
                FoodCategory.entries.forEach { add(it.name to it.label) }
            }
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                filters.forEach { (key, label) ->
                    FilterChip(
                        selected = selectedFilter == key,
                        onClick = { selectedFilter = key },
                        label = { Text(label, fontSize = 12.sp) },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = HealthColors.PrimaryGreen,
                            selectedLabelColor = Color.White
                        )
                    )
                }
            }

            Spacer(Modifier.height(6.dp))

            LazyColumn(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                items(filteredFoods, key = { it.id }) { food ->
                    val defaultKcal = food.kcalPer100g * (food.gramsPerUnit / 100f)
                    val subtitleText = if (food.defaultUnitName == "100克" || (food.defaultUnitName == "克" && food.gramsPerUnit == 1f)) {
                        "${FormatUtils.fmt1(food.kcalPer100g)}千卡/100g"
                    } else {
                        "${FormatUtils.fmt1(food.kcalPer100g)}千卡/100g · 1${food.defaultUnitName}(${FormatUtils.fmt1(food.gramsPerUnit)}g) ≈ ${FormatUtils.fmt1(defaultKcal)}千卡"
                    }
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = Color.White,
                        border = BorderStroke(1.dp, HealthColors.CardBorder),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(68.dp)
                            .clip(RoundedCornerShape(16.dp))
                            .clickable { pickedFoodId = food.id }
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 14.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Column(
                                modifier = Modifier.weight(1f),
                                verticalArrangement = Arrangement.Center
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Text(
                                        text = food.name,
                                        fontSize = 15.sp,
                                        lineHeight = 20.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        color = HealthColors.TextPrimary,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.weight(1f, fill = false)
                                    )
                                    if (food.brand.isNotBlank()) {
                                        Spacer(Modifier.width(6.dp))
                                        Surface(
                                            shape = RoundedCornerShape(6.dp),
                                            color = HealthColors.WaterSoftBg
                                        ) {
                                            Text(
                                                text = food.brand,
                                                fontSize = 10.sp,
                                                lineHeight = 13.sp,
                                                maxLines = 1,
                                                softWrap = false,
                                                color = HealthColors.WaterBlue,
                                                modifier = Modifier.padding(horizontal = 5.dp, vertical = 2.dp)
                                            )
                                        }
                                    }
                                    if (food.isCustom) {
                                        Spacer(Modifier.width(5.dp))
                                        Surface(
                                            shape = RoundedCornerShape(6.dp),
                                            color = HealthColors.SoftGreenBg
                                        ) {
                                            Text(
                                                text = "自建",
                                                fontSize = 10.sp,
                                                lineHeight = 13.sp,
                                                maxLines = 1,
                                                softWrap = false,
                                                color = HealthColors.PrimaryGreenDeep,
                                                modifier = Modifier.padding(horizontal = 5.dp, vertical = 2.dp)
                                            )
                                        }
                                    }
                                }
                                Spacer(Modifier.height(4.dp))
                                Text(
                                    text = subtitleText,
                                    fontSize = 11.sp,
                                    lineHeight = 15.sp,
                                    color = HealthColors.TextSecondary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            Spacer(Modifier.width(6.dp))
                            FavoriteStarButton(
                                isFavorite = food.isFavorite,
                                onClick = { onToggleFavorite(food) }
                            )
                        }
                    }
                }

                if (query.trim().length >= 2 && filteredFoods.isEmpty()) {
                    item(key = "ai_text_food_fallback") {
                        Surface(
                            shape = RoundedCornerShape(16.dp),
                            color = HealthColors.SoftGreenBg,
                            border = BorderStroke(1.dp, HealthColors.PrimaryGreen.copy(alpha = 0.35f)),
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(top = 6.dp)
                        ) {
                            Column(
                                modifier = Modifier.padding(14.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Text(
                                    text = "本地食物库暂未找到「${query.trim()}」",
                                    fontSize = 14.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = HealthColors.TextPrimary
                                )
                                Text(
                                    text = "可用 AI 根据你的文字描述自动分析每100g 6维营养与常见克重，一键存入本地食物库。",
                                    fontSize = 12.sp,
                                    color = HealthColors.TextSecondary
                                )
                                Button(
                                    onClick = {
                                        aiPrefillQuery = query.trim()
                                        showCreateCustom = true
                                    },
                                    shape = RoundedCornerShape(14.dp),
                                    colors = ButtonDefaults.buttonColors(containerColor = HealthColors.PrimaryGreen),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Icon(AppIcons.Sparkle, contentDescription = null, tint = Color.White, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(6.dp))
                                    Text("让 AI 搜索分析并添加到食物库", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 13.sp)
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    pickedFood?.let { f ->
        FoodPortionSheet(
            food = f,
            initialDate = selectedDate,
            initialMealType = mealType,
            onToggleFavorite = { onToggleFavorite(f) },
            onDismiss = { pickedFoodId = null },
            onConfirm = { date, meal, unit, amt, grams ->
                onAddFromCatalog(date, meal, f, unit, amt, grams)
                pickedFoodId = null
            }
        )
    }

    if (showQuickManual) {
        QuickManualFoodDialog(
            mealLabel = mealType.label,
            existingFoods = foods,
            onUseExistingFood = { matched ->
                showQuickManual = false
                pickedFoodId = matched.id
            },
            onDismiss = { showQuickManual = false },
            onConfirm = { newCustomFood, grams ->
                onAddQuickCustomAndLog(selectedDate, mealType, newCustomFood, grams)
                showQuickManual = false
            }
        )
    }

    if (showCreateCustom) {
        CustomFoodEditorDialog(
            existing = null,
            initialAiQuery = aiPrefillQuery,
            existingFoods = foods,
            aiConfig = aiConfig,
            onAnalyzeByText = onAnalyzeFoodByText,
            onUseExistingFood = { matched ->
                showCreateCustom = false
                pickedFoodId = matched.id
            },
            onOpenAiSettings = onOpenAiSettings,
            onDismiss = { showCreateCustom = false },
            onConfirm = { item ->
                scope.launch {
                    val saved = onSaveCustomFood(item)
                    showCreateCustom = false
                    if (saved.id > 0L) {
                        pickedFoodId = saved.id
                    }
                }
            }
        )
    }
}

@Composable
private fun QuickManualFoodDialog(
    mealLabel: String,
    existingFoods: List<FoodItemEntity>,
    onUseExistingFood: (FoodItemEntity) -> Unit,
    onDismiss: () -> Unit,
    onConfirm: (FoodItemEntity, Float) -> Unit
) {
    var name by remember { mutableStateOf("") }
    var category by remember { mutableStateOf(FoodCategory.HOME_DISH) }
    var gramsText by remember { mutableStateOf("100") }
    var kcal by remember { mutableStateOf("") }
    var carbs by remember { mutableStateOf("") }
    var protein by remember { mutableStateOf("") }
    var fat by remember { mutableStateOf("") }
    var fiber by remember { mutableStateOf("") }
    var minerals by remember { mutableStateOf("") }
    var vitamins by remember { mutableStateOf("") }

    val matchedExisting = remember(name, existingFoods) {
        if (name.trim().length < 2) null else CatalogMatcher.matchFood(name, "", existingFoods)?.food
    }
    val grams = gramsText.toFloatOrNull()?.coerceIn(1f, 3000f) ?: 100f
    val factor = 100f / grams
    val per100Kcal = (kcal.toFloatOrNull()?.coerceAtLeast(0f) ?: 0f) * factor

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("快捷建卡并记入$mealLabel", fontWeight = FontWeight.Bold, fontSize = 17.sp) },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = HealthColors.SoftGreenBg,
                    border = BorderStroke(1.dp, HealthColors.PrimaryGreen.copy(alpha = 0.3f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = "为确保餐次中每项食物均在库内可查，确认后会先自动归入「自建食物库」，再记入$mealLabel。",
                        fontSize = 11.sp,
                        lineHeight = 15.sp,
                        color = HealthColors.PrimaryGreenDeep,
                        modifier = Modifier.padding(8.dp)
                    )
                }
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text("食物名称（必填，如：公司鸡腿套餐）") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                if (matchedExisting != null) {
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = HealthColors.WaterSoftBg,
                        border = BorderStroke(1.dp, HealthColors.WaterBlue.copy(alpha = 0.35f)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 9.dp, vertical = 7.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "${if (matchedExisting.isCustom) "自建库" else "本地库"}已有「${matchedExisting.name}」",
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = HealthColors.WaterBlue
                                )
                                Text(
                                    text = "${FormatUtils.fmt1(matchedExisting.kcalPer100g)}千卡/100g",
                                    fontSize = 10.sp,
                                    color = HealthColors.TextSecondary
                                )
                            }
                            Surface(
                                shape = RoundedCornerShape(8.dp),
                                color = HealthColors.WaterBlue,
                                modifier = Modifier
                                    .clip(RoundedCornerShape(8.dp))
                                    .clickable { onUseExistingFood(matchedExisting) }
                            ) {
                                Text(
                                    text = "直接选用",
                                    fontSize = 11.sp,
                                    color = Color.White,
                                    fontWeight = FontWeight.Bold,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                                )
                            }
                        }
                    }
                }
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(5.dp)
                ) {
                    FoodCategory.entries.forEach { cat ->
                        FilterChip(
                            selected = category == cat,
                            onClick = { category = cat },
                            label = { Text(cat.label, fontSize = 10.sp) }
                        )
                    }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    OutlinedTextField(
                        value = kcal,
                        onValueChange = { kcal = it },
                        label = { Text("本份热量(千卡)") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        singleLine = true,
                        modifier = Modifier.weight(1.2f)
                    )
                    OutlinedTextField(
                        value = gramsText,
                        onValueChange = { gramsText = it },
                        label = { Text("本份克重(g)") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                }
                if (per100Kcal > 0f) {
                    Text(
                        text = "入库换算：约 ${FormatUtils.fmt1(per100Kcal)} 千卡 / 100g（1份 = ${grams.roundToInt()}g）",
                        fontSize = 11.sp,
                        color = HealthColors.PrimaryGreenDeep
                    )
                }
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
            }
        },
        confirmButton = {
            val k = kcal.toFloatOrNull()
            Button(
                onClick = {
                    val safeK = k ?: return@Button
                    val cleanName = name.trim()
                    if (cleanName.isBlank()) return@Button
                    val round1: (Float) -> Float = { v -> (v * 10f).roundToInt() / 10f }
                    val round2: (Float) -> Float = { v -> (v * 100f).roundToInt() / 100f }
                    val foodEntity = FoodItemEntity(
                        id = 0L,
                        name = cleanName,
                        category = category.name,
                        kcalPer100g = round1((safeK * factor).coerceAtLeast(0f)),
                        carbsPer100g = round1(((carbs.toFloatOrNull() ?: 0f) * factor).coerceAtLeast(0f)),
                        proteinPer100g = round1(((protein.toFloatOrNull() ?: 0f) * factor).coerceAtLeast(0f)),
                        fatPer100g = round1(((fat.toFloatOrNull() ?: 0f) * factor).coerceAtLeast(0f)),
                        fiberPer100g = round1(((fiber.toFloatOrNull() ?: 0f) * factor).coerceAtLeast(0f)),
                        mineralsPer100g = round2(((minerals.toFloatOrNull() ?: 0f) * factor).coerceAtLeast(0f)),
                        vitaminsPer100g = round2(((vitamins.toFloatOrNull() ?: 0f) * factor).coerceAtLeast(0f)),
                        defaultUnitName = "份",
                        gramsPerUnit = round1(grams),
                        isCustom = true
                    )
                    onConfirm(foodEntity, grams)
                },
                enabled = name.trim().isNotBlank() && k != null && k >= 0f,
                colors = ButtonDefaults.buttonColors(containerColor = HealthColors.PrimaryGreen)
            ) { Text("归入自建库并记录", color = Color.White, fontWeight = FontWeight.Bold) }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("取消") } }
    )
}

@Composable
fun CreateCustomFoodDialog(
    onDismiss: () -> Unit,
    onConfirm: (String, FoodCategory, Float, Float, Float, Float, Float, Float, Float, String, Float) -> Unit
) {
    var name by remember { mutableStateOf("") }
    var category by remember { mutableStateOf(FoodCategory.HOME_DISH) }
    var kcal by remember { mutableStateOf("") }
    var carbs by remember { mutableStateOf("0") }
    var protein by remember { mutableStateOf("0") }
    var fat by remember { mutableStateOf("0") }
    var fiber by remember { mutableStateOf("0") }
    var minerals by remember { mutableStateOf("0") }
    var vitamins by remember { mutableStateOf("0") }
    var unitName by remember { mutableStateOf("份") }
    var gramsPerUnit by remember { mutableStateOf("100") }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("新建自定义食物（每100克）", fontWeight = FontWeight.Bold) },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedTextField(value = name, onValueChange = { name = it }, label = { Text("食物名称") }, singleLine = true)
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
                OutlinedTextField(value = kcal, onValueChange = { kcal = it }, label = { Text("热量 (千卡/100g)") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal), singleLine = true)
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
                    OutlinedTextField(value = unitName, onValueChange = { unitName = it }, label = { Text("常用单位(如碗/份)") }, modifier = Modifier.weight(1f), singleLine = true)
                    OutlinedTextField(value = gramsPerUnit, onValueChange = { gramsPerUnit = it }, label = { Text("每单位克数") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal), modifier = Modifier.weight(1f), singleLine = true)
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val k = kcal.toFloatOrNull() ?: return@Button
                    if (name.isBlank()) return@Button
                    onConfirm(
                        name,
                        category,
                        k,
                        carbs.toFloatOrNull() ?: 0f,
                        protein.toFloatOrNull() ?: 0f,
                        fat.toFloatOrNull() ?: 0f,
                        fiber.toFloatOrNull() ?: 0f,
                        minerals.toFloatOrNull() ?: 0f,
                        vitamins.toFloatOrNull() ?: 0f,
                        unitName,
                        gramsPerUnit.toFloatOrNull() ?: 100f
                    )
                },
                colors = ButtonDefaults.buttonColors(containerColor = HealthColors.PrimaryGreen)
            ) { Text("创建") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("取消") } }
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ExercisePickerSheet(
    exercises: List<ExerciseItemEntity>,
    weightKg: Float,
    aiConfig: AiVisionConfig = AiVisionConfig(),
    onAnalyzeExerciseByText: suspend (String) -> Result<AiGeneratedExerciseResult> = { Result.failure(IllegalStateException("未配置 AI")) },
    onOpenAiSettings: () -> Unit = {},
    onOpenAiWorkoutScan: () -> Unit = {},
    onDismiss: () -> Unit,
    onConfirm: (ExerciseItemEntity, Int, Float, String) -> Unit,
    onSaveCustomExercise: suspend (ExerciseItemEntity) -> ExerciseItemEntity
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val scope = rememberCoroutineScope()
    var query by remember { mutableStateOf("") }
    var selectedCat by remember { mutableStateOf("ALL") }
    var selectedExerciseId by remember { mutableStateOf<Long?>(exercises.firstOrNull()?.id) }
    var durationText by remember { mutableStateOf("30") }
    var manualKcalText by remember { mutableStateOf("") }
    var note by remember { mutableStateOf("") }
    var showCreateCustom by remember { mutableStateOf(false) }
    var aiPrefillQuery by remember { mutableStateOf("") }

    val selectedItem = remember(exercises, selectedExerciseId) {
        selectedExerciseId?.let { id -> exercises.firstOrNull { it.id == id } } ?: exercises.firstOrNull()
    }

    val filtered = remember(exercises, query, selectedCat) {
        exercises.filter {
            (query.isBlank() || it.name.contains(query.trim(), ignoreCase = true)) &&
                (selectedCat == "ALL" || it.category == selectedCat)
        }
    }

    val durationMin = durationText.toIntOrNull()?.coerceAtLeast(1) ?: 30
    val autoKcal = selectedItem?.let {
        ExerciseAndFastingCalculator.calculateExerciseCalories(it.metValue, weightKg, durationMin)
    } ?: 0f
    val effectiveKcal = manualKcalText.toFloatOrNull() ?: autoKcal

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
                .padding(horizontal = 16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("记录运动消耗", fontSize = 18.sp, fontWeight = FontWeight.Bold, color = HealthColors.TextPrimary)
                IconButton(onClick = onDismiss) { Icon(Icons.Rounded.Close, contentDescription = "关闭") }
            }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = HealthColors.WaterSoftBg,
                    border = BorderStroke(1.dp, HealthColors.WaterBlue.copy(alpha = 0.4f)),
                    modifier = Modifier
                        .height(32.dp)
                        .clip(RoundedCornerShape(16.dp))
                        .clickable { onOpenAiWorkoutScan() }
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(AppIcons.PhotoCamera, contentDescription = null, tint = HealthColors.WaterBlue, modifier = Modifier.size(14.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("AI 识图记运动", color = HealthColors.WaterBlue, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                    }
                }
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = Color(0xFFF3F0FF),
                    border = BorderStroke(1.dp, HealthColors.NutriMineralPurple.copy(alpha = 0.4f)),
                    modifier = Modifier
                        .height(32.dp)
                        .clip(RoundedCornerShape(16.dp))
                        .clickable {
                            aiPrefillQuery = query.trim()
                            showCreateCustom = true
                        }
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(AppIcons.Sparkle, contentDescription = null, tint = HealthColors.NutriMineralPurple, modifier = Modifier.size(14.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("AI 文字建运动", color = HealthColors.NutriMineralPurple, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                    }
                }
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = Color.White,
                    border = BorderStroke(1.dp, HealthColors.CardBorder),
                    modifier = Modifier
                        .height(32.dp)
                        .clip(RoundedCornerShape(16.dp))
                        .clickable {
                            aiPrefillQuery = ""
                            showCreateCustom = true
                        }
                ) {
                    Box(
                        modifier = Modifier.padding(horizontal = 10.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text("+ 自定义运动", color = HealthColors.WaterBlue, fontSize = 12.sp, fontWeight = FontWeight.Medium)
                    }
                }
            }

            OutlinedTextField(
                value = query,
                onValueChange = { query = it },
                placeholder = { Text("搜索运动类型（如：健走、跑步、力量训练）") },
                leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null) },
                singleLine = true,
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier.fillMaxWidth()
            )

            Row(
                modifier = Modifier.horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                FilterChip(
                    selected = selectedCat == "ALL",
                    onClick = { selectedCat = "ALL" },
                    label = { Text("全部", fontSize = 12.sp) }
                )
                ExerciseCategory.entries.forEach { cat ->
                    FilterChip(
                        selected = selectedCat == cat.name,
                        onClick = { selectedCat = cat.name },
                        label = { Text(cat.label, fontSize = 12.sp) }
                    )
                }
            }

            LazyColumn(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                items(filtered, key = { it.id }) { ex ->
                    val isSel = selectedItem?.id == ex.id
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = if (isSel) HealthColors.WaterSoftBg else Color.White,
                        border = BorderStroke(1.dp, if (isSel) HealthColors.WaterBlue else HealthColors.CardBorder),
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(14.dp))
                            .clickable {
                                selectedExerciseId = ex.id
                                manualKcalText = ""
                            }
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 11.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier.weight(1f)
                            ) {
                                Text(
                                    ex.name,
                                    fontSize = 14.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = HealthColors.TextPrimary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f, fill = false)
                                )
                                if (ex.isCustom) {
                                    Spacer(Modifier.width(5.dp))
                                    Surface(shape = RoundedCornerShape(5.dp), color = HealthColors.WaterSoftBg) {
                                        Text(
                                            "自建",
                                            fontSize = 10.sp,
                                            color = HealthColors.WaterBlue,
                                            modifier = Modifier.padding(horizontal = 4.dp, vertical = 1.dp)
                                        )
                                    }
                                }
                            }
                            Spacer(Modifier.width(6.dp))
                            Text("MET ${FormatUtils.fmt1(ex.metValue)}", fontSize = 12.sp, color = HealthColors.WaterBlue)
                        }
                    }
                }

                if (query.trim().length >= 2 && filtered.isEmpty()) {
                    item(key = "ai_text_exercise_fallback") {
                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = HealthColors.WaterSoftBg,
                            border = BorderStroke(1.dp, HealthColors.WaterBlue.copy(alpha = 0.35f)),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(
                                modifier = Modifier.padding(12.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Text(
                                    text = "运动库暂未找到「${query.trim()}」",
                                    fontSize = 13.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = HealthColors.TextPrimary
                                )
                                Button(
                                    onClick = {
                                        aiPrefillQuery = query.trim()
                                        showCreateCustom = true
                                    },
                                    shape = RoundedCornerShape(14.dp),
                                    colors = ButtonDefaults.buttonColors(containerColor = HealthColors.WaterBlue),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Icon(AppIcons.Sparkle, contentDescription = null, tint = Color.White, modifier = Modifier.size(15.dp))
                                    Spacer(Modifier.width(5.dp))
                                    Text("让 AI 评估 MET 并加入运动库", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 12.sp)
                                }
                            }
                        }
                    }
                }
            }

            // Bottom editor for selected exercise
            Surface(
                shape = RoundedCornerShape(20.dp),
                color = Color.White,
                border = BorderStroke(1.dp, HealthColors.CardBorder),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = selectedItem?.name ?: "请先选择或新建运动",
                            fontSize = 15.sp,
                            fontWeight = FontWeight.Bold,
                            color = HealthColors.TextPrimary
                        )
                        Text(
                            text = "预计消耗 ${FormatUtils.fmt1(effectiveKcal)} 千卡",
                            fontSize = 15.sp,
                            fontWeight = FontWeight.Bold,
                            color = HealthColors.WaterBlue
                        )
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        listOf(15, 30, 45, 60).forEach { mins ->
                            FilterChip(
                                selected = durationText == mins.toString(),
                                onClick = { durationText = mins.toString() },
                                label = { Text("${mins}分钟", fontSize = 12.sp) }
                            )
                        }
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(
                            value = durationText,
                            onValueChange = { durationText = it },
                            label = { Text("时长(分钟)") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                        OutlinedTextField(
                            value = manualKcalText,
                            onValueChange = { manualKcalText = it },
                            label = { Text("手填千卡(可选)") },
                            placeholder = { Text(FormatUtils.fmt1(autoKcal)) },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                    }
                    Button(
                        onClick = {
                            val chosen = selectedItem ?: return@Button
                            if (chosen.id <= 0L) return@Button
                            onConfirm(
                                chosen,
                                durationMin,
                                effectiveKcal,
                                note
                            )
                        },
                        enabled = selectedItem != null && selectedItem.id > 0L,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp),
                        shape = RoundedCornerShape(24.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = HealthColors.WaterBlue)
                    ) {
                        Text("保存运动记录", fontWeight = FontWeight.Bold, color = Color.White)
                    }
                }
            }
            Spacer(Modifier.height(4.dp))
        }
    }

    if (showCreateCustom) {
        CustomExerciseEditorDialog(
            existing = null,
            initialAiQuery = aiPrefillQuery,
            existingExercises = exercises,
            aiConfig = aiConfig,
            onAnalyzeByText = onAnalyzeExerciseByText,
            onUseExistingExercise = { matched ->
                selectedExerciseId = matched.id
                manualKcalText = ""
                showCreateCustom = false
            },
            onOpenAiSettings = onOpenAiSettings,
            onDismiss = { showCreateCustom = false },
            onConfirm = { item ->
                scope.launch {
                    val saved = onSaveCustomExercise(item)
                    if (saved.id > 0L) {
                        selectedExerciseId = saved.id
                    }
                    manualKcalText = ""
                    showCreateCustom = false
                }
            }
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun WaterLogSheet(
    currentMl: Int,
    goalMl: Int,
    cupPresets: List<Int>,
    logs: List<WaterLogEntity>,
    onAddWater: (Int, String) -> Unit,
    onDeleteWater: (Long) -> Unit,
    onDismiss: () -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var selectedDrink by remember { mutableStateOf(DrinkType.WATER) }
    var customMlText by remember { mutableStateOf("") }
    val progress = if (goalMl > 0) (currentMl.toFloat() / goalMl.toFloat()).coerceIn(0f, 1f) else 0f

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = HealthColors.PageBg,
        shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(horizontal = 20.dp, vertical = 6.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("喝水打卡", fontSize = 18.sp, fontWeight = FontWeight.Bold, color = HealthColors.TextPrimary)
                IconButton(onClick = onDismiss) { Icon(Icons.Rounded.Close, contentDescription = "关闭") }
            }

            Surface(shape = RoundedCornerShape(18.dp), color = Color.White, modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.Bottom
                    ) {
                        Text(
                            text = "$currentMl ml",
                            fontSize = 28.sp,
                            fontWeight = FontWeight.Bold,
                            color = HealthColors.WaterBlue
                        )
                        Text("每日目标 $goalMl ml", fontSize = 13.sp, color = HealthColors.TextSecondary)
                    }
                    Spacer(Modifier.height(8.dp))
                    LinearProgressIndicator(
                        progress = { progress },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(8.dp)
                            .clip(RoundedCornerShape(4.dp)),
                        color = HealthColors.WaterBlue,
                        trackColor = HealthColors.WaterSoftBg
                    )
                }
            }

            // Drink type row
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                DrinkType.entries.forEach { d ->
                    FilterChip(
                        selected = selectedDrink == d,
                        onClick = { selectedDrink = d },
                        label = { Text(d.label, fontSize = 12.sp) },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = HealthColors.WaterBlue,
                            selectedLabelColor = Color.White
                        )
                    )
                }
            }

            // Quick preset buttons
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                cupPresets.forEach { ml ->
                    Button(
                        onClick = { onAddWater(ml, selectedDrink.name) },
                        modifier = Modifier.weight(1f),
                        shape = RoundedCornerShape(14.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = HealthColors.WaterSoftBg,
                            contentColor = HealthColors.WaterBlue
                        ),
                        contentPadding = androidx.compose.foundation.layout.PaddingValues(vertical = 10.dp)
                    ) {
                        Text("+${ml}ml", fontWeight = FontWeight.Bold, fontSize = 13.sp)
                    }
                }
            }

            // Custom input
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedTextField(
                    value = customMlText,
                    onValueChange = { customMlText = it },
                    placeholder = { Text("自定义毫升数") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true,
                    modifier = Modifier.weight(1f)
                )
                Button(
                    onClick = {
                        customMlText.toIntOrNull()?.takeIf { it > 0 }?.let {
                            onAddWater(it, selectedDrink.name)
                            customMlText = ""
                        }
                    },
                    shape = RoundedCornerShape(14.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = HealthColors.WaterBlue)
                ) {
                    Icon(Icons.Rounded.Add, contentDescription = null)
                    Text("添加")
                }
            }

            // Today's logs
            if (logs.isNotEmpty()) {
                Text("今日饮水明细", fontSize = 13.sp, fontWeight = FontWeight.SemiBold, color = HealthColors.TextSecondary)
                val fmt = remember { DateTimeFormatter.ofPattern("HH:mm") }
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(140.dp)
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    logs.forEach { item ->
                        val timeStr = Instant.ofEpochMilli(item.createdAt)
                            .atZone(ZoneId.systemDefault())
                            .toLocalTime()
                            .format(fmt)
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = Color.White,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(
                                    text = "$timeStr · ${DrinkType.fromName(item.drinkType).label} +${item.amountMl}ml",
                                    fontSize = 13.sp,
                                    color = HealthColors.TextPrimary
                                )
                                IconButton(onClick = { onDeleteWater(item.id) }, modifier = Modifier.size(26.dp)) {
                                    Icon(AppIcons.DeleteOutline, contentDescription = "删除", tint = HealthColors.TextMuted, modifier = Modifier.size(17.dp))
                                }
                            }
                        }
                    }
                }
            }
            Spacer(Modifier.height(6.dp))
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun NutritionDetailSheet(
    dateLabel: String,
    totalCalories: Float,
    breakdown: List<NutritionItemBreakdown>,
    onDismiss: () -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = HealthColors.PageBg,
        shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 8.dp)
        ) {
            NutritionStructureCard(
                title = "饮食结构 · 6 维营养分析",
                subtitle = "$dateLabel（参考小米运动健康每日营养分类）",
                totalCalories = totalCalories,
                breakdown = breakdown
            )
            Spacer(Modifier.height(16.dp))
        }
    }
}
