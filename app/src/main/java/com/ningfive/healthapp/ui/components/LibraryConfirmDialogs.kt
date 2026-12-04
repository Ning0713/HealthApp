package com.ningfive.healthapp.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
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
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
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
import com.ningfive.healthapp.data.ai.RecognizedMealItem
import com.ningfive.healthapp.data.local.entity.ExerciseCategory
import com.ningfive.healthapp.data.local.entity.ExerciseItemEntity
import com.ningfive.healthapp.data.local.entity.FoodCategory
import com.ningfive.healthapp.data.local.entity.FoodItemEntity
import com.ningfive.healthapp.domain.matcher.CatalogMatcher
import com.ningfive.healthapp.ui.theme.FormatUtils
import com.ningfive.healthapp.ui.theme.HealthColors
import kotlin.math.roundToInt

data class NewExerciseLibraryDraft(
    val key: String,
    val name: String,
    val category: ExerciseCategory,
    val metValue: Float,
    val contextHint: String = ""
)

@Composable
fun CatalogFoodSearchDialog(
    initialQuery: String,
    foods: List<FoodItemEntity>,
    title: String = "从本地/自建食物库匹配",
    onSelect: (FoodItemEntity) -> Unit,
    onDismiss: () -> Unit
) {
    var query by remember(initialQuery) { mutableStateOf(initialQuery) }
    val candidates = remember(foods, query) {
        CatalogMatcher.searchFoodCandidates(query, foods, limit = 40)
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(title, fontWeight = FontWeight.Bold, fontSize = 17.sp)
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = query,
                    onValueChange = { query = it },
                    placeholder = { Text("输入食物名或品牌检索", fontSize = 12.sp) },
                    leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null, modifier = Modifier.size(18.dp)) },
                    trailingIcon = {
                        if (query.isNotEmpty()) {
                            IconButton(onClick = { query = "" }) {
                                Icon(Icons.Rounded.Close, contentDescription = "清空", modifier = Modifier.size(16.dp))
                            }
                        }
                    },
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth()
                )
                if (candidates.isEmpty()) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 20.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text("本地及自建食物库中暂未找到相关食物", fontSize = 12.sp, color = HealthColors.TextMuted)
                    }
                } else {
                    LazyColumn(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(max = 320.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        items(candidates, key = { it.id }) { food ->
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = Color.White,
                                border = BorderStroke(1.dp, HealthColors.CardBorder),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(12.dp))
                                    .clickable { onSelect(food) }
                            ) {
                                Column(modifier = Modifier.padding(horizontal = 12.dp, vertical = 9.dp)) {
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Text(
                                            text = food.name,
                                            fontSize = 14.sp,
                                            fontWeight = FontWeight.SemiBold,
                                            color = HealthColors.TextPrimary,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                            modifier = Modifier.weight(1f, fill = false)
                                        )
                                        if (food.brand.isNotBlank()) {
                                            Spacer(Modifier.width(5.dp))
                                            Surface(shape = RoundedCornerShape(5.dp), color = HealthColors.WaterSoftBg) {
                                                Text(
                                                    text = food.brand,
                                                    fontSize = 10.sp,
                                                    color = HealthColors.WaterBlue,
                                                    modifier = Modifier.padding(horizontal = 4.dp, vertical = 1.dp)
                                                )
                                            }
                                        }
                                        Spacer(Modifier.width(5.dp))
                                        Surface(
                                            shape = RoundedCornerShape(5.dp),
                                            color = if (food.isCustom) HealthColors.SoftGreenBg else HealthColors.SegmentedBg
                                        ) {
                                            Text(
                                                text = if (food.isCustom) "自建库" else "本地库",
                                                fontSize = 10.sp,
                                                color = if (food.isCustom) HealthColors.PrimaryGreenDeep else HealthColors.TextSecondary,
                                                modifier = Modifier.padding(horizontal = 4.dp, vertical = 1.dp)
                                            )
                                        }
                                    }
                                    Spacer(Modifier.height(2.dp))
                                    Text(
                                        text = "${FormatUtils.fmt1(food.kcalPer100g)}千卡/100g · 碳${FormatUtils.fmt1(food.carbsPer100g)} 蛋${FormatUtils.fmt1(food.proteinPer100g)} 脂${FormatUtils.fmt1(food.fatPer100g)}",
                                        fontSize = 11.sp,
                                        color = HealthColors.TextSecondary,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {},
        dismissButton = { TextButton(onClick = onDismiss) { Text("关闭") } }
    )
}

@Composable
fun CatalogExerciseSearchDialog(
    initialQuery: String,
    exercises: List<ExerciseItemEntity>,
    title: String = "从本地/自建运动库匹配",
    onSelect: (ExerciseItemEntity) -> Unit,
    onDismiss: () -> Unit
) {
    var query by remember(initialQuery) { mutableStateOf(initialQuery) }
    val candidates = remember(exercises, query) {
        CatalogMatcher.searchExerciseCandidates(query, exercises, limit = 40)
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title, fontWeight = FontWeight.Bold, fontSize = 17.sp) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = query,
                    onValueChange = { query = it },
                    placeholder = { Text("输入运动名称搜索", fontSize = 12.sp) },
                    leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null, modifier = Modifier.size(18.dp)) },
                    trailingIcon = {
                        if (query.isNotEmpty()) {
                            IconButton(onClick = { query = "" }) {
                                Icon(Icons.Rounded.Close, contentDescription = "清空", modifier = Modifier.size(16.dp))
                            }
                        }
                    },
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth()
                )
                if (candidates.isEmpty()) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 20.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text("本地及自建运动库中暂未找到相关运动", fontSize = 12.sp, color = HealthColors.TextMuted)
                    }
                } else {
                    LazyColumn(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(max = 320.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        items(candidates, key = { it.id }) { ex ->
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = Color.White,
                                border = BorderStroke(1.dp, HealthColors.CardBorder),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(12.dp))
                                    .clickable { onSelect(ex) }
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 12.dp, vertical = 10.dp),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        modifier = Modifier.weight(1f)
                                    ) {
                                        Text(
                                            text = ex.name,
                                            fontSize = 14.sp,
                                            fontWeight = FontWeight.SemiBold,
                                            color = HealthColors.TextPrimary,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                            modifier = Modifier.weight(1f, fill = false)
                                        )
                                        Spacer(Modifier.width(5.dp))
                                        Surface(
                                            shape = RoundedCornerShape(5.dp),
                                            color = if (ex.isCustom) HealthColors.WaterSoftBg else HealthColors.SegmentedBg
                                        ) {
                                            Text(
                                                text = if (ex.isCustom) "自建库" else "本地库",
                                                fontSize = 10.sp,
                                                color = if (ex.isCustom) HealthColors.WaterBlue else HealthColors.TextSecondary,
                                                modifier = Modifier.padding(horizontal = 4.dp, vertical = 1.dp)
                                            )
                                        }
                                    }
                                    Spacer(Modifier.width(6.dp))
                                    Text(
                                        text = "MET ${FormatUtils.fmt1(ex.metValue)}",
                                        fontSize = 12.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        color = HealthColors.WaterBlue
                                    )
                                }
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {},
        dismissButton = { TextButton(onClick = onDismiss) { Text("关闭") } }
    )
}

private data class EditableNewFoodForm(
    val name: String,
    val brand: String,
    val category: FoodCategory,
    val kcalText: String,
    val carbsText: String,
    val proteinText: String,
    val fatText: String,
    val fiberText: String,
    val mineralsText: String,
    val vitaminsText: String,
    val unitName: String,
    val gramsPerUnitText: String,
    val note: String
)

@Composable
fun ConfirmNewFoodsToLibraryDialog(
    unmatchedItems: List<RecognizedMealItem>,
    targetMealLabel: String,
    allFoods: List<FoodItemEntity>,
    onDismiss: () -> Unit,
    onConfirm: (Map<String, FoodItemEntity>) -> Unit
) {
    val forms = remember(unmatchedItems) {
        mutableStateMapOf<String, EditableNewFoodForm>().apply {
            unmatchedItems.forEach { item ->
                put(
                    item.id,
                    EditableNewFoodForm(
                        name = item.name,
                        brand = item.brand,
                        category = item.category,
                        kcalText = FormatUtils.fmt1(item.kcalPer100g),
                        carbsText = FormatUtils.fmt1(item.carbsPer100g),
                        proteinText = FormatUtils.fmt1(item.proteinPer100g),
                        fatText = FormatUtils.fmt1(item.fatPer100g),
                        fiberText = FormatUtils.fmt1(item.fiberPer100g),
                        mineralsText = FormatUtils.fmt2(item.mineralsPer100g),
                        vitaminsText = FormatUtils.fmt2(item.vitaminsPer100g),
                        unitName = item.defaultUnitName.ifBlank { item.unitName.ifBlank { "份" } },
                        gramsPerUnitText = FormatUtils.fmt1(item.gramsPerUnit.coerceAtLeast(1f)),
                        note = item.note
                    )
                )
            }
        }
    }
    val mappedExisting = remember(unmatchedItems) {
        mutableStateMapOf<String, FoodItemEntity>()
    }
    var pickingForItemId by remember { mutableStateOf<String?>(null) }

    val allValid = unmatchedItems.all { item ->
        if (mappedExisting.containsKey(item.id)) {
            true
        } else {
            val f = forms[item.id]
            f != null && f.name.trim().isNotBlank() && (f.kcalText.toFloatOrNull()?.let { it >= 0f } == true)
        }
    }
    val newCustomCount = unmatchedItems.count { !mappedExisting.containsKey(it.id) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(
                text = "确认归入自建食物库",
                fontWeight = FontWeight.Bold,
                fontSize = 17.sp
            )
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 460.dp)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = HealthColors.SoftGreenBg,
                    border = BorderStroke(1.dp, HealthColors.PrimaryGreen.copy(alpha = 0.3f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = "以下 ${unmatchedItems.size} 项食物在本地库与自建库中均未收录。请先核对并可自行调节每100g热量与营养数值，确认归入「自建食物库」后将自动记入${targetMealLabel}。",
                        fontSize = 11.sp,
                        lineHeight = 16.sp,
                        color = HealthColors.PrimaryGreenDeep,
                        modifier = Modifier.padding(10.dp)
                    )
                }

                unmatchedItems.forEachIndexed { idx, item ->
                    val bound = mappedExisting[item.id]
                    val form = forms[item.id] ?: return@forEachIndexed

                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = Color.White,
                        border = BorderStroke(
                            1.dp,
                            if (bound != null) HealthColors.PrimaryGreen else HealthColors.CardBorder
                        ),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(10.dp),
                            verticalArrangement = Arrangement.spacedBy(7.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(
                                    text = "新食物 ${idx + 1} · 本次 ${item.estimatedGrams.roundToInt()}g",
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = HealthColors.TextPrimary
                                )
                                Surface(
                                    shape = RoundedCornerShape(10.dp),
                                    color = if (bound != null) HealthColors.SegmentedBg else HealthColors.WaterSoftBg,
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(10.dp))
                                        .clickable {
                                            if (bound != null) {
                                                mappedExisting.remove(item.id)
                                            } else {
                                                pickingForItemId = item.id
                                            }
                                        }
                                ) {
                                    Text(
                                        text = if (bound != null) "改为新建入库" else "改选库内已有",
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        color = if (bound != null) HealthColors.TextSecondary else HealthColors.WaterBlue,
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                                    )
                                }
                            }

                            if (bound != null) {
                                val mealKcal = (bound.kcalPer100g * item.estimatedGrams / 100f).roundToInt()
                                Surface(
                                    shape = RoundedCornerShape(10.dp),
                                    color = HealthColors.SoftGreenBg,
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Column(modifier = Modifier.padding(8.dp)) {
                                        Text(
                                            text = "已改绑${if (bound.isCustom) "自建库" else "本地库"}：${bound.name}",
                                            fontSize = 13.sp,
                                            fontWeight = FontWeight.Bold,
                                            color = HealthColors.PrimaryGreenDeep
                                        )
                                        Text(
                                            text = "${FormatUtils.fmt1(bound.kcalPer100g)}千卡/100g · 本次 ${item.estimatedGrams.roundToInt()}g 约 $mealKcal 千卡",
                                            fontSize = 11.sp,
                                            color = HealthColors.TextSecondary
                                        )
                                    }
                                }
                            } else {
                                val previewKcal = ((form.kcalText.toFloatOrNull() ?: 0f) * item.estimatedGrams / 100f).roundToInt()
                                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    OutlinedTextField(
                                        value = form.name,
                                        onValueChange = { forms[item.id] = form.copy(name = it) },
                                        label = { Text("食物名称", fontSize = 11.sp) },
                                        singleLine = true,
                                        modifier = Modifier.weight(1.4f)
                                    )
                                    OutlinedTextField(
                                        value = form.brand,
                                        onValueChange = { forms[item.id] = form.copy(brand = it) },
                                        label = { Text("品牌", fontSize = 11.sp) },
                                        singleLine = true,
                                        modifier = Modifier.weight(1f)
                                    )
                                }
                                Row(
                                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                                    horizontalArrangement = Arrangement.spacedBy(5.dp)
                                ) {
                                    FoodCategory.entries.forEach { cat ->
                                        FilterChip(
                                            selected = form.category == cat,
                                            onClick = { forms[item.id] = form.copy(category = cat) },
                                            label = { Text(cat.label, fontSize = 10.sp) },
                                            colors = FilterChipDefaults.filterChipColors(
                                                selectedContainerColor = HealthColors.PrimaryGreen,
                                                selectedLabelColor = Color.White
                                            )
                                        )
                                    }
                                }
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    OutlinedTextField(
                                        value = form.kcalText,
                                        onValueChange = { forms[item.id] = form.copy(kcalText = it) },
                                        label = { Text("千卡/100g", fontSize = 11.sp) },
                                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                        singleLine = true,
                                        modifier = Modifier.weight(1f)
                                    )
                                    Text(
                                        text = "本次 ≈ ${previewKcal}千卡",
                                        fontSize = 12.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = HealthColors.PrimaryGreenDeep
                                    )
                                }
                                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    OutlinedTextField(
                                        value = form.carbsText,
                                        onValueChange = { forms[item.id] = form.copy(carbsText = it) },
                                        label = { Text("碳水g", fontSize = 10.sp) },
                                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                        singleLine = true,
                                        modifier = Modifier.weight(1f)
                                    )
                                    OutlinedTextField(
                                        value = form.proteinText,
                                        onValueChange = { forms[item.id] = form.copy(proteinText = it) },
                                        label = { Text("蛋白g", fontSize = 10.sp) },
                                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                        singleLine = true,
                                        modifier = Modifier.weight(1f)
                                    )
                                    OutlinedTextField(
                                        value = form.fatText,
                                        onValueChange = { forms[item.id] = form.copy(fatText = it) },
                                        label = { Text("脂肪g", fontSize = 10.sp) },
                                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                        singleLine = true,
                                        modifier = Modifier.weight(1f)
                                    )
                                }
                                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    OutlinedTextField(
                                        value = form.fiberText,
                                        onValueChange = { forms[item.id] = form.copy(fiberText = it) },
                                        label = { Text("纤维g", fontSize = 10.sp) },
                                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                        singleLine = true,
                                        modifier = Modifier.weight(1f)
                                    )
                                    OutlinedTextField(
                                        value = form.mineralsText,
                                        onValueChange = { forms[item.id] = form.copy(mineralsText = it) },
                                        label = { Text("矿物质g", fontSize = 10.sp) },
                                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                        singleLine = true,
                                        modifier = Modifier.weight(1f)
                                    )
                                    OutlinedTextField(
                                        value = form.vitaminsText,
                                        onValueChange = { forms[item.id] = form.copy(vitaminsText = it) },
                                        label = { Text("维生素g", fontSize = 10.sp) },
                                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                        singleLine = true,
                                        modifier = Modifier.weight(1f)
                                    )
                                }
                                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    OutlinedTextField(
                                        value = form.unitName,
                                        onValueChange = { forms[item.id] = form.copy(unitName = it) },
                                        label = { Text("常用单位", fontSize = 10.sp) },
                                        singleLine = true,
                                        modifier = Modifier.weight(1f)
                                    )
                                    OutlinedTextField(
                                        value = form.gramsPerUnitText,
                                        onValueChange = { forms[item.id] = form.copy(gramsPerUnitText = it) },
                                        label = { Text("每单位克数", fontSize = 10.sp) },
                                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                        singleLine = true,
                                        modifier = Modifier.weight(1f)
                                    )
                                }
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val result = linkedMapOf<String, FoodItemEntity>()
                    unmatchedItems.forEach { item ->
                        val bound = mappedExisting[item.id]
                        if (bound != null) {
                            result[item.id] = bound
                        } else {
                            val form = forms[item.id] ?: return@forEach
                            val kcal = form.kcalText.toFloatOrNull()?.coerceAtLeast(0f) ?: item.kcalPer100g
                            result[item.id] = FoodItemEntity(
                                id = 0L,
                                name = form.name.trim(),
                                brand = form.brand.trim(),
                                category = form.category.name,
                                kcalPer100g = kcal,
                                carbsPer100g = form.carbsText.toFloatOrNull()?.coerceAtLeast(0f) ?: 0f,
                                proteinPer100g = form.proteinText.toFloatOrNull()?.coerceAtLeast(0f) ?: 0f,
                                fatPer100g = form.fatText.toFloatOrNull()?.coerceAtLeast(0f) ?: 0f,
                                fiberPer100g = form.fiberText.toFloatOrNull()?.coerceAtLeast(0f) ?: 0f,
                                mineralsPer100g = form.mineralsText.toFloatOrNull()?.coerceAtLeast(0f) ?: 0f,
                                vitaminsPer100g = form.vitaminsText.toFloatOrNull()?.coerceAtLeast(0f) ?: 0f,
                                defaultUnitName = form.unitName.trim().ifBlank { "份" },
                                gramsPerUnit = form.gramsPerUnitText.toFloatOrNull()?.coerceIn(1f, 3000f) ?: 100f,
                                aliases = listOfNotNull(form.brand.trim().takeIf { it.isNotBlank() }, "AI识图").joinToString(","),
                                ingredientsNote = form.note.trim(),
                                isCustom = true
                            )
                        }
                    }
                    onConfirm(result)
                },
                enabled = allValid,
                colors = ButtonDefaults.buttonColors(containerColor = HealthColors.PrimaryGreen)
            ) {
                Text(
                    text = if (newCustomCount > 0) "确认入库并记入$targetMealLabel" else "确认记入$targetMealLabel",
                    color = Color.White,
                    fontWeight = FontWeight.Bold,
                    fontSize = 12.sp
                )
            }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("返回调整") } }
    )

    pickingForItemId?.let { targetId ->
        val currentName = forms[targetId]?.name.orEmpty()
        CatalogFoodSearchDialog(
            initialQuery = currentName,
            foods = allFoods,
            onSelect = { food ->
                mappedExisting[targetId] = food
                pickingForItemId = null
            },
            onDismiss = { pickingForItemId = null }
        )
    }
}

private data class EditableNewExerciseForm(
    val name: String,
    val category: ExerciseCategory,
    val metText: String
)

@Composable
fun ConfirmNewExercisesToLibraryDialog(
    drafts: List<NewExerciseLibraryDraft>,
    allExercises: List<ExerciseItemEntity>,
    title: String = "确认归入自建运动库",
    subtitle: String = "以下运动在本地运动库与自建运动库中均未收录。请先核对并可自由调节名称、分类与 MET 强度，确认归入「自建运动库」后再写入运动列表。",
    confirmButtonText: String = "确认入库并记录",
    onDismiss: () -> Unit,
    onConfirm: (Map<String, ExerciseItemEntity>) -> Unit
) {
    val forms = remember(drafts) {
        mutableStateMapOf<String, EditableNewExerciseForm>().apply {
            drafts.forEach { d ->
                put(
                    d.key,
                    EditableNewExerciseForm(
                        name = d.name,
                        category = d.category,
                        metText = FormatUtils.fmt1(d.metValue)
                    )
                )
            }
        }
    }
    val mappedExisting = remember(drafts) {
        mutableStateMapOf<String, ExerciseItemEntity>()
    }
    var pickingForKey by remember { mutableStateOf<String?>(null) }

    val allValid = drafts.all { d ->
        if (mappedExisting.containsKey(d.key)) {
            true
        } else {
            val f = forms[d.key]
            f != null && f.name.trim().isNotBlank() && (f.metText.toFloatOrNull()?.let { it in 1f..25f } == true)
        }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title, fontWeight = FontWeight.Bold, fontSize = 17.sp) },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 440.dp)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = HealthColors.WaterSoftBg,
                    border = BorderStroke(1.dp, HealthColors.WaterBlue.copy(alpha = 0.3f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = subtitle,
                        fontSize = 11.sp,
                        lineHeight = 16.sp,
                        color = HealthColors.WaterBlue,
                        modifier = Modifier.padding(10.dp)
                    )
                }

                drafts.forEachIndexed { idx, draft ->
                    val bound = mappedExisting[draft.key]
                    val form = forms[draft.key] ?: return@forEachIndexed
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = Color.White,
                        border = BorderStroke(
                            1.dp,
                            if (bound != null) HealthColors.WaterBlue else HealthColors.CardBorder
                        ),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(10.dp),
                            verticalArrangement = Arrangement.spacedBy(7.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(
                                    text = buildString {
                                        append("新运动 ${idx + 1}")
                                        if (draft.contextHint.isNotBlank()) append(" · ${draft.contextHint}")
                                    },
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = HealthColors.TextPrimary,
                                    modifier = Modifier.weight(1f)
                                )
                                Surface(
                                    shape = RoundedCornerShape(10.dp),
                                    color = if (bound != null) HealthColors.SegmentedBg else HealthColors.WaterSoftBg,
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(10.dp))
                                        .clickable {
                                            if (bound != null) {
                                                mappedExisting.remove(draft.key)
                                            } else {
                                                pickingForKey = draft.key
                                            }
                                        }
                                ) {
                                    Text(
                                        text = if (bound != null) "改为新建入库" else "改选库内已有",
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        color = if (bound != null) HealthColors.TextSecondary else HealthColors.WaterBlue,
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                                    )
                                }
                            }

                            if (bound != null) {
                                Surface(
                                    shape = RoundedCornerShape(10.dp),
                                    color = HealthColors.WaterSoftBg,
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Column(modifier = Modifier.padding(8.dp)) {
                                        Text(
                                            text = "已改绑${if (bound.isCustom) "自建运动库" else "本地运动库"}：${bound.name}",
                                            fontSize = 13.sp,
                                            fontWeight = FontWeight.Bold,
                                            color = HealthColors.WaterBlue
                                        )
                                        Text(
                                            text = "强度 MET ${FormatUtils.fmt1(bound.metValue)}",
                                            fontSize = 11.sp,
                                            color = HealthColors.TextSecondary
                                        )
                                    }
                                }
                            } else {
                                OutlinedTextField(
                                    value = form.name,
                                    onValueChange = { forms[draft.key] = form.copy(name = it) },
                                    label = { Text("运动名称", fontSize = 11.sp) },
                                    singleLine = true,
                                    modifier = Modifier.fillMaxWidth()
                                )
                                OutlinedTextField(
                                    value = form.metText,
                                    onValueChange = { forms[draft.key] = form.copy(metText = it) },
                                    label = { Text("强度 MET 值（1.0~25.0）", fontSize = 11.sp) },
                                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                    singleLine = true,
                                    modifier = Modifier.fillMaxWidth()
                                )
                                Row(
                                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                                    horizontalArrangement = Arrangement.spacedBy(5.dp)
                                ) {
                                    ExerciseCategory.entries.forEach { cat ->
                                        FilterChip(
                                            selected = form.category == cat,
                                            onClick = { forms[draft.key] = form.copy(category = cat) },
                                            label = { Text(cat.label, fontSize = 10.sp) },
                                            colors = FilterChipDefaults.filterChipColors(
                                                selectedContainerColor = HealthColors.WaterBlue,
                                                selectedLabelColor = Color.White
                                            )
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val result = linkedMapOf<String, ExerciseItemEntity>()
                    drafts.forEach { d ->
                        val bound = mappedExisting[d.key]
                        if (bound != null) {
                            result[d.key] = bound
                        } else {
                            val f = forms[d.key] ?: return@forEach
                            val met = f.metText.toFloatOrNull()?.coerceIn(1f, 25f) ?: d.metValue
                            result[d.key] = ExerciseItemEntity(
                                id = 0L,
                                name = f.name.trim(),
                                category = f.category.name,
                                metValue = met,
                                isCustom = true
                            )
                        }
                    }
                    onConfirm(result)
                },
                enabled = allValid,
                colors = ButtonDefaults.buttonColors(containerColor = HealthColors.WaterBlue)
            ) {
                Text(confirmButtonText, color = Color.White, fontWeight = FontWeight.Bold, fontSize = 12.sp)
            }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("取消") } }
    )

    pickingForKey?.let { key ->
        val currentName = forms[key]?.name.orEmpty()
        CatalogExerciseSearchDialog(
            initialQuery = currentName,
            exercises = allExercises,
            onSelect = { ex ->
                mappedExisting[key] = ex
                pickingForKey = null
            },
            onDismiss = { pickingForKey = null }
        )
    }
}
