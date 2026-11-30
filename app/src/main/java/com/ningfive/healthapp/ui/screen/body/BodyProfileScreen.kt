package com.ningfive.healthapp.ui.screen.body

import com.ningfive.healthapp.ui.theme.AppIcons
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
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
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.ningfive.healthapp.data.local.entity.BodyMetricType
import com.ningfive.healthapp.domain.calculator.BmiCategory
import com.ningfive.healthapp.ui.components.BodyTrendChartCanvas
import com.ningfive.healthapp.ui.theme.FormatUtils
import com.ningfive.healthapp.ui.theme.HealthCard
import com.ningfive.healthapp.ui.theme.HealthColors
import java.time.LocalDate
import kotlin.math.abs

@Composable
fun BodyProfileScreen(viewModel: BodyViewModel) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    var showAddSheet by remember { mutableStateOf(false) }
    var showEditGoalDialog by remember { mutableStateOf(false) }
    var showBmiInfoDialog by remember { mutableStateOf(false) }

    val selectedLatest = state.latestByMetric[state.selectedMetric]

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(HealthColors.PageBg)
            .statusBarsPadding(),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item(key = "title") {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("身体档案", fontSize = 22.sp, fontWeight = FontWeight.Bold, color = HealthColors.TextPrimary)
                Surface(
                    shape = CircleShape,
                    color = HealthColors.PrimaryGreen,
                    modifier = Modifier
                        .size(36.dp)
                        .clip(CircleShape)
                        .clickable { showAddSheet = true }
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(Icons.Rounded.Add, contentDescription = "记身体数据", tint = Color.White)
                    }
                }
            }
        }

        // 4-segment time range bar matching ShiKaKa s_body.png
        item(key = "range_bar") {
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = HealthColors.SegmentedBg,
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(modifier = Modifier.padding(3.dp)) {
                    BodyTimeRange.entries.forEach { range ->
                        val active = state.selectedRange == range
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .clip(RoundedCornerShape(11.dp))
                                .background(if (active) Color.White else Color.Transparent)
                                .clickable { viewModel.selectRange(range) }
                                .padding(vertical = 8.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = range.label,
                                fontSize = 13.sp,
                                fontWeight = if (active) FontWeight.Bold else FontWeight.Normal,
                                color = if (active) HealthColors.TextPrimary else HealthColors.TextSecondary
                            )
                        }
                    }
                }
            }
        }

        // Trend chart card
        item(key = "trend_card") {
            HealthCard {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Box(
                            modifier = Modifier
                                .size(24.dp)
                                .clip(RoundedCornerShape(6.dp))
                                .background(HealthColors.PrimaryGreen),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(AppIcons.BarChart, contentDescription = null, tint = Color.White, modifier = Modifier.size(16.dp))
                        }
                        Spacer(Modifier.width(8.dp))
                        Text(
                            text = "${state.selectedMetric.label}：${
                                selectedLatest?.let { "${FormatUtils.fmt1(it.value)} ${state.selectedMetric.unit}" } ?: "暂无记录"
                            }",
                            fontSize = 16.sp,
                            fontWeight = FontWeight.Bold,
                            color = HealthColors.TextPrimary
                        )
                    }
                    Text(
                        text = "+ 记录",
                        fontSize = 13.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = HealthColors.PrimaryGreen,
                        modifier = Modifier
                            .clip(RoundedCornerShape(10.dp))
                            .clickable { showAddSheet = true }
                            .padding(horizontal = 8.dp, vertical = 4.dp)
                    )
                }

                Spacer(Modifier.height(12.dp))

                BodyTrendChartCanvas(
                    points = state.trendPoints,
                    unit = state.selectedMetric.unit,
                    targetValue = if (state.selectedMetric == BodyMetricType.WEIGHT) state.targetWeightKg else null
                )
            }
        }

        // Weight Goal Hero Card (Initial -> Target + progress bar, matching ShiKaKa s_body.png)
        item(key = "goal_hero") {
            HealthCard {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.weight(1f)) {
                        Text(
                            text = FormatUtils.fmt1(state.initialWeightKg),
                            fontSize = 28.sp,
                            fontWeight = FontWeight.Bold,
                            color = HealthColors.TextPrimary
                        )
                        Text("初始体重(kg)", fontSize = 12.sp, color = HealthColors.TextSecondary)
                    }

                    Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.weight(1f)) {
                        val delta = state.weightChangeFromInitial
                        val deltaStr = when {
                            delta < -0.05f -> "已减 ${FormatUtils.fmt1(abs(delta))} kg"
                            delta > 0.05f -> "增加 ${FormatUtils.fmt1(delta)} kg"
                            else -> "保持初始"
                        }
                        Surface(shape = RoundedCornerShape(12.dp), color = HealthColors.SoftGreenBg) {
                            Text(
                                text = deltaStr,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = HealthColors.PrimaryGreenDeep,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                            )
                        }
                        Spacer(Modifier.height(4.dp))
                        Text("→ 目标冲刺 →", fontSize = 11.sp, color = HealthColors.TextMuted)
                    }

                    Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.weight(1f)) {
                        Text(
                            text = FormatUtils.fmt1(state.targetWeightKg),
                            fontSize = 28.sp,
                            fontWeight = FontWeight.Bold,
                            color = HealthColors.PrimaryGreen
                        )
                        Text("目标体重(kg)", fontSize = 12.sp, color = HealthColors.TextSecondary)
                    }
                }

                Spacer(Modifier.height(14.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        LinearProgressIndicator(
                            progress = { state.goalProgressFraction },
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(10.dp)
                                .clip(RoundedCornerShape(5.dp)),
                            color = HealthColors.PrimaryGreen,
                            trackColor = HealthColors.SoftGreenBg
                        )
                        Spacer(Modifier.height(6.dp))
                        Text(
                            text = "目标创建 ${state.daysSinceGoalStart} 天 · 完成度 ${(state.goalProgressFraction * 100).toInt()}%",
                            fontSize = 12.sp,
                            color = HealthColors.TextSecondary
                        )
                    }
                    Spacer(Modifier.width(10.dp))
                    IconButton(
                        onClick = { showEditGoalDialog = true },
                        modifier = Modifier
                            .size(34.dp)
                            .clip(CircleShape)
                            .background(HealthColors.SegmentedBg)
                    ) {
                        Icon(Icons.Rounded.Edit, contentDescription = "修改目标", tint = HealthColors.TextPrimary, modifier = Modifier.size(16.dp))
                    }
                }
            }
        }

        // 2-Column Metric Grid (Row 1: Weight + BMI, then Body Fat + 5 circumferences)
        item(key = "metric_grid_row1") {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                // Weight Card
                val weightSelected = state.selectedMetric == BodyMetricType.WEIGHT
                val weightInfo = state.latestByMetric[BodyMetricType.WEIGHT]
                Surface(
                    shape = RoundedCornerShape(20.dp),
                    color = Color.Transparent,
                    border = if (!weightSelected) BorderStroke(1.dp, HealthColors.CardBorder) else null,
                    modifier = Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(20.dp))
                        .background(
                            if (weightSelected) {
                                Brush.linearGradient(listOf(HealthColors.PrimaryGreen, HealthColors.PrimaryGreenSoft))
                            } else {
                                Brush.linearGradient(listOf(Color.White, Color.White))
                            }
                        )
                        .clickable { viewModel.selectMetric(BodyMetricType.WEIGHT) }
                ) {
                    Column(modifier = Modifier.padding(16.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                "体重",
                                fontSize = 15.sp,
                                fontWeight = FontWeight.Bold,
                                color = if (weightSelected) Color.White else HealthColors.TextPrimary
                            )
                            Text(
                                "+",
                                fontSize = 20.sp,
                                color = if (weightSelected) Color.White else HealthColors.PrimaryGreen,
                                modifier = Modifier.clickable { showAddSheet = true }
                            )
                        }
                        Spacer(Modifier.height(10.dp))
                        Text(
                            text = weightInfo?.let { "${FormatUtils.fmt1(it.value)} 公斤" } ?: "待记录",
                            fontSize = 20.sp,
                            fontWeight = FontWeight.Bold,
                            color = if (weightSelected) Color.White else HealthColors.PrimaryGreen
                        )
                        Spacer(Modifier.height(4.dp))
                        Text(
                            text = weightInfo?.let { "更新于 ${it.date}" } ?: "立即点击添加",
                            fontSize = 11.sp,
                            color = if (weightSelected) Color.White.copy(alpha = 0.85f) else HealthColors.TextMuted
                        )
                    }
                }

                // BMI Card
                val bmiColor = when (state.bmiCategory) {
                    BmiCategory.NORMAL -> HealthColors.PrimaryGreen
                    BmiCategory.UNDERWEIGHT -> HealthColors.WaterBlue
                    BmiCategory.OVERWEIGHT -> HealthColors.StatusOrange
                    BmiCategory.OBESE -> HealthColors.StatusRed
                    null -> HealthColors.TextMuted
                }
                Surface(
                    shape = RoundedCornerShape(20.dp),
                    color = Color.White,
                    border = BorderStroke(1.dp, HealthColors.PrimaryGreen.copy(alpha = 0.45f)),
                    modifier = Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(20.dp))
                        .clickable { showBmiInfoDialog = true }
                ) {
                    Column(modifier = Modifier.padding(16.dp)) {
                        Text("BMI", fontSize = 15.sp, fontWeight = FontWeight.Bold, color = HealthColors.TextPrimary)
                        Spacer(Modifier.height(10.dp))
                        Text(
                            text = if (state.bmi > 0f) {
                                "${FormatUtils.fmt1(state.bmi)} ${state.bmiCategory?.label.orEmpty()}"
                            } else "待计算",
                            fontSize = 20.sp,
                            fontWeight = FontWeight.Bold,
                            color = bmiColor
                        )
                        Spacer(Modifier.height(4.dp))
                        Text(
                            text = "身高 ${FormatUtils.fmt1(state.heightCm)}cm · 什么是BMI",
                            fontSize = 11.sp,
                            color = HealthColors.TextMuted
                        )
                    }
                }
            }
        }

        // Remaining 6 metrics in 3 rows of 2
        val extraMetrics = listOf(
            BodyMetricType.BODY_FAT to BodyMetricType.CHEST,
            BodyMetricType.WAIST to BodyMetricType.HIP,
            BodyMetricType.ARM to BodyMetricType.THIGH
        )
        items(extraMetrics) { (leftMetric, rightMetric) ->
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                MetricGridTile(
                    metric = leftMetric,
                    info = state.latestByMetric[leftMetric],
                    selected = state.selectedMetric == leftMetric,
                    onSelect = { viewModel.selectMetric(leftMetric) },
                    onQuickAdd = { showAddSheet = true },
                    modifier = Modifier.weight(1f)
                )
                MetricGridTile(
                    metric = rightMetric,
                    info = state.latestByMetric[rightMetric],
                    selected = state.selectedMetric == rightMetric,
                    onSelect = { viewModel.selectMetric(rightMetric) },
                    onQuickAdd = { showAddSheet = true },
                    modifier = Modifier.weight(1f)
                )
            }
        }

        // History list
        if (state.allRecordsDesc.isNotEmpty()) {
            item(key = "history_label") {
                Text(
                    "历史身体记录",
                    fontSize = 15.sp,
                    fontWeight = FontWeight.Bold,
                    color = HealthColors.TextPrimary,
                    modifier = Modifier.padding(top = 4.dp)
                )
            }
            items(state.allRecordsDesc.take(20), key = { it.id }) { rec ->
                HealthCard(contentPadding = 14.dp) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(rec.date, fontSize = 13.sp, fontWeight = FontWeight.Bold, color = HealthColors.TextPrimary)
                            Spacer(Modifier.height(3.dp))
                            val parts = buildList {
                                rec.weightKg?.let { add("体重 ${FormatUtils.fmt1(it)}kg") }
                                rec.bodyFatPercent?.let { add("体脂 ${FormatUtils.fmt1(it)}%") }
                                rec.chestCm?.let { add("胸围 ${FormatUtils.fmt1(it)}cm") }
                                rec.waistCm?.let { add("腰围 ${FormatUtils.fmt1(it)}cm") }
                                rec.hipCm?.let { add("臀围 ${FormatUtils.fmt1(it)}cm") }
                                rec.armCm?.let { add("臂围 ${FormatUtils.fmt1(it)}cm") }
                                rec.thighCm?.let { add("腿围 ${FormatUtils.fmt1(it)}cm") }
                            }
                            Text(parts.joinToString(" · "), fontSize = 12.sp, color = HealthColors.TextSecondary)
                        }
                        IconButton(onClick = { viewModel.deleteRecord(rec.id) }, modifier = Modifier.size(28.dp)) {
                            Icon(AppIcons.DeleteOutline, contentDescription = "删除", tint = HealthColors.TextMuted, modifier = Modifier.size(18.dp))
                        }
                    }
                }
            }
        }

        item { Spacer(Modifier.height(80.dp)) }
    }

    if (showAddSheet) {
        BodyRecordInputSheet(
            latestWeight = state.latestWeightKg ?: state.initialWeightKg,
            onDismiss = { showAddSheet = false },
            onConfirm = { date, w, bf, chest, waist, hip, arm, thigh, note ->
                viewModel.saveBodyRecord(date, w, bf, chest, waist, hip, arm, thigh, note)
                showAddSheet = false
            }
        )
    }

    if (showEditGoalDialog) {
        var initText by remember { mutableStateOf(FormatUtils.fmt1(state.initialWeightKg)) }
        var targetText by remember { mutableStateOf(FormatUtils.fmt1(state.targetWeightKg)) }
        AlertDialog(
            onDismissRequest = { showEditGoalDialog = false },
            title = { Text("修改体重目标", fontWeight = FontWeight.Bold) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedTextField(
                        value = initText,
                        onValueChange = { initText = it },
                        label = { Text("初始体重 (kg)") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        singleLine = true
                    )
                    OutlinedTextField(
                        value = targetText,
                        onValueChange = { targetText = it },
                        label = { Text("目标体重 (kg)") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        singleLine = true
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        val i = initText.toFloatOrNull() ?: return@Button
                        val t = targetText.toFloatOrNull() ?: return@Button
                        viewModel.updateWeightGoal(i, t)
                        showEditGoalDialog = false
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = HealthColors.PrimaryGreen)
                ) { Text("保存") }
            },
            dismissButton = { TextButton(onClick = { showEditGoalDialog = false }) { Text("取消") } }
        )
    }

    if (showBmiInfoDialog) {
        AlertDialog(
            onDismissRequest = { showBmiInfoDialog = false },
            title = { Text("BMI 参考标准（中国成人）", fontWeight = FontWeight.Bold) },
            text = {
                Text(
                    "BMI = 体重(kg) ÷ 身高(m)²\n\n" +
                        "• < 18.5：偏瘦\n" +
                        "• 18.5 ~ 23.9：正常健康区间\n" +
                        "• 24.0 ~ 27.9：超重\n" +
                        "• ≥ 28.0：肥胖\n\n" +
                        (state.bmiCategory?.advice ?: "完善身高与体重后即可自动计算。")
                )
            },
            confirmButton = { TextButton(onClick = { showBmiInfoDialog = false }) { Text("知道了") } }
        )
    }
}

@Composable
private fun MetricGridTile(
    metric: BodyMetricType,
    info: MetricLatestInfo?,
    selected: Boolean,
    onSelect: () -> Unit,
    onQuickAdd: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        shape = RoundedCornerShape(20.dp),
        color = if (selected) HealthColors.SoftGreenBg else Color.White,
        border = BorderStroke(1.dp, if (selected) HealthColors.PrimaryGreen else HealthColors.CardBorder),
        modifier = modifier
            .clip(RoundedCornerShape(20.dp))
            .clickable { onSelect() }
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(metric.label, fontSize = 15.sp, fontWeight = FontWeight.Bold, color = HealthColors.TextPrimary)
                Icon(
                    Icons.Rounded.Add,
                    contentDescription = "添加${metric.label}",
                    tint = HealthColors.TextPrimary,
                    modifier = Modifier
                        .size(20.dp)
                        .clickable { onQuickAdd() }
                )
            }
            Spacer(Modifier.height(10.dp))
            Text(
                text = info?.let { "${FormatUtils.fmt1(it.value)} ${metric.unit}" } ?: "待记录",
                fontSize = 18.sp,
                fontWeight = FontWeight.Bold,
                color = HealthColors.PrimaryGreen
            )
            Spacer(Modifier.height(4.dp))
            Text(
                text = info?.let {
                    val dStr = it.deltaFromFirst?.let { d ->
                        val sign = if (d > 0f) "+" else ""
                        " · 累计 $sign${FormatUtils.fmt1(d)}"
                    }.orEmpty()
                    "${it.date}$dStr"
                } ?: "立即点击添加",
                fontSize = 11.sp,
                color = HealthColors.TextMuted
            )
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun BodyRecordInputSheet(
    latestWeight: Float,
    onDismiss: () -> Unit,
    onConfirm: (LocalDate, Float?, Float?, Float?, Float?, Float?, Float?, Float?, String) -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var dateOffsetDays by remember { mutableStateOf(0) }
    val selectedDate = LocalDate.now().minusDays(dateOffsetDays.toLong())

    var weight by remember { mutableStateOf(FormatUtils.fmt1(latestWeight)) }
    var bodyFat by remember { mutableStateOf("") }
    var chest by remember { mutableStateOf("") }
    var waist by remember { mutableStateOf("") }
    var hip by remember { mutableStateOf("") }
    var arm by remember { mutableStateOf("") }
    var thigh by remember { mutableStateOf("") }
    var note by remember { mutableStateOf("") }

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
                .padding(horizontal = 20.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("记录体重与围度", fontSize = 18.sp, fontWeight = FontWeight.Bold, color = HealthColors.TextPrimary)
                IconButton(onClick = onDismiss) { Icon(Icons.Rounded.Close, contentDescription = "关闭") }
            }

            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf(0 to "今天", 1 to "昨天", 2 to "前天").forEach { (off, label) ->
                    val active = dateOffsetDays == off
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = if (active) HealthColors.PrimaryGreen else Color.White,
                        border = BorderStroke(1.dp, if (active) HealthColors.PrimaryGreen else HealthColors.CardBorder),
                        modifier = Modifier
                            .clip(RoundedCornerShape(14.dp))
                            .clickable { dateOffsetDays = off }
                    ) {
                        Text(
                            text = "$label (${LocalDate.now().minusDays(off.toLong()).monthValue}/${LocalDate.now().minusDays(off.toLong()).dayOfMonth})",
                            fontSize = 12.sp,
                            color = if (active) Color.White else HealthColors.TextSecondary,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                        )
                    }
                }
            }

            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = weight,
                    onValueChange = { weight = it },
                    label = { Text("体重 (kg)") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    singleLine = true,
                    modifier = Modifier.weight(1f)
                )
                OutlinedTextField(
                    value = bodyFat,
                    onValueChange = { bodyFat = it },
                    label = { Text("体脂率 (%)") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    singleLine = true,
                    modifier = Modifier.weight(1f)
                )
            }

            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(value = chest, onValueChange = { chest = it }, label = { Text("胸围 (cm)") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal), singleLine = true, modifier = Modifier.weight(1f))
                OutlinedTextField(value = waist, onValueChange = { waist = it }, label = { Text("腰围 (cm)") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal), singleLine = true, modifier = Modifier.weight(1f))
            }

            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(value = hip, onValueChange = { hip = it }, label = { Text("臀围 (cm)") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal), singleLine = true, modifier = Modifier.weight(1f))
                OutlinedTextField(value = arm, onValueChange = { arm = it }, label = { Text("臂围 (cm)") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal), singleLine = true, modifier = Modifier.weight(1f))
                OutlinedTextField(value = thigh, onValueChange = { thigh = it }, label = { Text("腿围 (cm)") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal), singleLine = true, modifier = Modifier.weight(1f))
            }

            OutlinedTextField(
                value = note,
                onValueChange = { note = it },
                label = { Text("备注（如：晨起空腹）") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )

            Button(
                onClick = {
                    onConfirm(
                        selectedDate,
                        weight.toFloatOrNull(),
                        bodyFat.toFloatOrNull(),
                        chest.toFloatOrNull(),
                        waist.toFloatOrNull(),
                        hip.toFloatOrNull(),
                        arm.toFloatOrNull(),
                        thigh.toFloatOrNull(),
                        note
                    )
                },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(50.dp),
                shape = RoundedCornerShape(25.dp),
                colors = ButtonDefaults.buttonColors(containerColor = HealthColors.PrimaryGreen)
            ) {
                Text("保存记录", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 15.sp)
            }
            Spacer(Modifier.height(8.dp))
        }
    }
}
