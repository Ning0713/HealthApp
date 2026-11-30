package com.ningfive.healthapp.ui.screen.fasting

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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.ningfive.healthapp.data.local.entity.FastingPlan
import com.ningfive.healthapp.data.local.entity.FastingStatus
import com.ningfive.healthapp.domain.calculator.ExerciseAndFastingCalculator
import com.ningfive.healthapp.domain.calculator.FastingMetabolicStage
import com.ningfive.healthapp.ui.components.FastingClockGauge
import com.ningfive.healthapp.ui.theme.FormatUtils
import com.ningfive.healthapp.ui.theme.HealthCard
import com.ningfive.healthapp.ui.theme.HealthColors
import kotlinx.coroutines.delay
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import kotlin.math.roundToInt

@Composable
fun FastingScreen(viewModel: FastingViewModel) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    var nowMillis by remember { mutableLongStateOf(System.currentTimeMillis()) }
    var showPlanSheet by remember { mutableStateOf(false) }
    var showGuideDialog by remember { mutableStateOf(false) }

    LaunchedEffect(state.activeSession?.id) {
        while (state.activeSession != null) {
            nowMillis = System.currentTimeMillis()
            delay(1000L)
        }
    }

    val activeProgress = state.activeSession?.let {
        ExerciseAndFastingCalculator.evaluateFastingProgress(
            startTimeMillis = it.startTimeMillis,
            plannedEndTimeMillis = it.plannedEndTimeMillis,
            nowMillis = nowMillis
        )
    }

    val timeFmt = remember { DateTimeFormatter.ofPattern("M月d日 HH:mm") }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(HealthColors.PageBg)
            .statusBarsPadding(),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // Top right "了解轻断食" pill matching ShiKaKa s_fasting.png
        item(key = "top_row") {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "轻断食",
                    fontSize = 22.sp,
                    fontWeight = FontWeight.Bold,
                    color = HealthColors.TextPrimary
                )
                Surface(
                    shape = RoundedCornerShape(18.dp),
                    color = Color.White,
                    border = BorderStroke(1.dp, HealthColors.PrimaryGreen),
                    modifier = Modifier
                        .clip(RoundedCornerShape(18.dp))
                        .clickable { showGuideDialog = true }
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            AppIcons.Book,
                            contentDescription = null,
                            tint = HealthColors.PrimaryGreen,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(Modifier.width(5.dp))
                        Text("了解轻断食", fontSize = 12.sp, color = HealthColors.TextPrimary, fontWeight = FontWeight.Medium)
                    }
                }
            }
        }

        // Main Hero Card: Plan pill + Clock Gauge + CTA
        item(key = "hero_clock") {
            HealthCard(contentPadding = 20.dp) {
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    val planLabel = if (state.activeSession != null) {
                        "进行中 · ${state.activeSession!!.planType}"
                    } else if (state.selectedPlan == FastingPlan.CUSTOM) {
                        "断食计划 ${state.customHours}-${(24 - state.customHours).coerceAtLeast(0)}"
                    } else {
                        "断食计划 ${state.selectedPlan.code}"
                    }

                    Surface(
                        shape = RoundedCornerShape(18.dp),
                        color = HealthColors.SoftGreenBg,
                        modifier = Modifier
                            .clip(RoundedCornerShape(18.dp))
                            .clickable(enabled = state.activeSession == null) { showPlanSheet = true }
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 16.dp, vertical = 7.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = planLabel,
                                fontSize = 14.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = HealthColors.PrimaryGreen
                            )
                            if (state.activeSession == null) {
                                Spacer(Modifier.width(4.dp))
                                Icon(
                                    Icons.Rounded.KeyboardArrowDown,
                                    contentDescription = "切换方案",
                                    tint = HealthColors.PrimaryGreen,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        }
                    }

                    Spacer(Modifier.height(10.dp))

                    Text(
                        text = if (activeProgress != null) {
                            "当前处于：${activeProgress.stage.title}"
                        } else {
                            "点击上方切换断食计划目标"
                        },
                        fontSize = 18.sp,
                        fontWeight = FontWeight.Bold,
                        color = HealthColors.TextPrimary
                    )
                    Spacer(Modifier.height(4.dp))
                    Text(
                        text = activeProgress?.stage?.description ?: state.selectedPlan.description,
                        fontSize = 12.sp,
                        color = HealthColors.TextSecondary,
                        textAlign = androidx.compose.ui.text.style.TextAlign.Center
                    )

                    Spacer(Modifier.height(18.dp))

                    FastingClockGauge(
                        fastingHours = state.activeSession?.targetFastingHours ?: state.effectiveFastingHours,
                        activeProgress = activeProgress
                    )

                    if (state.activeSession != null) {
                        val s = state.activeSession!!
                        val startStr = Instant.ofEpochMilli(s.startTimeMillis)
                            .atZone(ZoneId.systemDefault()).format(timeFmt)
                        val endStr = Instant.ofEpochMilli(s.plannedEndTimeMillis)
                            .atZone(ZoneId.systemDefault()).format(timeFmt)
                        Spacer(Modifier.height(16.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Surface(
                                shape = RoundedCornerShape(14.dp),
                                color = HealthColors.PageBg,
                                modifier = Modifier.weight(1f)
                            ) {
                                Column(
                                    modifier = Modifier.padding(10.dp),
                                    horizontalAlignment = Alignment.CenterHorizontally
                                ) {
                                    Text("开始时间", fontSize = 11.sp, color = HealthColors.TextMuted)
                                    Text(startStr, fontSize = 13.sp, fontWeight = FontWeight.SemiBold, color = HealthColors.TextPrimary)
                                }
                            }
                            Surface(
                                shape = RoundedCornerShape(14.dp),
                                color = HealthColors.PageBg,
                                modifier = Modifier.weight(1f)
                            ) {
                                Column(
                                    modifier = Modifier.padding(10.dp),
                                    horizontalAlignment = Alignment.CenterHorizontally
                                ) {
                                    Text("预计结束", fontSize = 11.sp, color = HealthColors.TextMuted)
                                    Text(endStr, fontSize = 13.sp, fontWeight = FontWeight.SemiBold, color = HealthColors.PrimaryGreenDeep)
                                }
                            }
                        }

                        // Quick backdate/adjust start time controls
                        Spacer(Modifier.height(10.dp))
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text("修正开始:", fontSize = 11.sp, color = HealthColors.TextMuted)
                            OutlinedButton(
                                onClick = { viewModel.adjustActiveStartTime(-60) },
                                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 2.dp),
                                modifier = Modifier.height(30.dp)
                            ) { Text("-1小时", fontSize = 11.sp) }
                            OutlinedButton(
                                onClick = { viewModel.adjustActiveStartTime(-15) },
                                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 2.dp),
                                modifier = Modifier.height(30.dp)
                            ) { Text("-15分", fontSize = 11.sp) }
                            OutlinedButton(
                                onClick = { viewModel.adjustActiveStartTime(15) },
                                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 2.dp),
                                modifier = Modifier.height(30.dp)
                            ) { Text("+15分", fontSize = 11.sp) }
                        }
                    }

                    Spacer(Modifier.height(18.dp))

                    Box(
                        modifier = Modifier
                            .width(200.dp)
                            .height(50.dp)
                            .clip(RoundedCornerShape(25.dp))
                            .background(
                                Brush.horizontalGradient(
                                    if (state.activeSession != null) {
                                        listOf(HealthColors.StatusOrange, Color(0xFFF2A93B))
                                    } else {
                                        listOf(HealthColors.PrimaryGreen, HealthColors.PrimaryGreenSoft)
                                    }
                                )
                            )
                            .clickable {
                                if (state.activeSession != null) {
                                    viewModel.finishActiveFasting()
                                } else {
                                    viewModel.startFasting()
                                }
                            },
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = if (state.activeSession != null) "结束断食" else "开始断食",
                            color = Color.White,
                            fontSize = 16.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }
        }

        // 4 Metabolic Stage Cards
        item(key = "metabolic_stages") {
            HealthCard {
                Text("身体代谢阶段", fontSize = 16.sp, fontWeight = FontWeight.Bold, color = HealthColors.TextPrimary)
                Spacer(Modifier.height(10.dp))
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    FastingMetabolicStage.entries.forEach { stage ->
                        val isCurrent = activeProgress?.stage == stage
                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = if (isCurrent) HealthColors.SoftGreenBg else HealthColors.PageBg,
                            border = if (isCurrent) BorderStroke(1.dp, HealthColors.PrimaryGreen) else null,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier.padding(12.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Text(
                                            text = stage.title,
                                            fontSize = 14.sp,
                                            fontWeight = FontWeight.Bold,
                                            color = if (isCurrent) HealthColors.PrimaryGreenDeep else HealthColors.TextPrimary
                                        )
                                        Spacer(Modifier.width(8.dp))
                                        Text(stage.hourRangeLabel, fontSize = 11.sp, color = HealthColors.PrimaryGreen)
                                    }
                                    Spacer(Modifier.height(2.dp))
                                    Text(stage.description, fontSize = 12.sp, color = HealthColors.TextSecondary)
                                }
                                if (isCurrent) {
                                    Icon(Icons.Rounded.CheckCircle, contentDescription = null, tint = HealthColors.PrimaryGreen)
                                }
                            }
                        }
                    }
                }
            }
        }

        // Summary stats
        item(key = "fasting_stats") {
            HealthCard {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceEvenly
                ) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(
                            text = state.completedCount.toString(),
                            fontSize = 24.sp,
                            fontWeight = FontWeight.Bold,
                            color = HealthColors.PrimaryGreen
                        )
                        Text("累计完成次", fontSize = 12.sp, color = HealthColors.TextSecondary)
                    }
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(
                            text = FormatUtils.fmt1(state.totalCompletedHours),
                            fontSize = 24.sp,
                            fontWeight = FontWeight.Bold,
                            color = HealthColors.PrimaryGreenDeep
                        )
                        Text("累计断食小时", fontSize = 12.sp, color = HealthColors.TextSecondary)
                    }
                }
            }
        }

        // History list
        if (state.historySessions.isNotEmpty()) {
            item(key = "history_header") {
                Text(
                    text = "断食历史记录",
                    fontSize = 15.sp,
                    fontWeight = FontWeight.Bold,
                    color = HealthColors.TextPrimary,
                    modifier = Modifier.padding(top = 4.dp)
                )
            }
            items(state.historySessions, key = { it.id }) { session ->
                val end = session.endTimeMillis ?: session.plannedEndTimeMillis
                val hours = ((end - session.startTimeMillis).coerceAtLeast(0L) / 3_600_000f)
                val startStr = Instant.ofEpochMilli(session.startTimeMillis)
                    .atZone(ZoneId.systemDefault()).format(timeFmt)
                val isOk = session.status == FastingStatus.COMPLETED.name

                HealthCard(contentPadding = 14.dp) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text(
                                    text = "${session.planType} 计划",
                                    fontSize = 14.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = HealthColors.TextPrimary
                                )
                                Spacer(Modifier.width(8.dp))
                                Surface(
                                    shape = RoundedCornerShape(8.dp),
                                    color = if (isOk) HealthColors.SoftGreenBg else HealthColors.SegmentedBg
                                ) {
                                    Text(
                                        text = if (isOk) "已达标" else "提前结束",
                                        fontSize = 10.sp,
                                        color = if (isOk) HealthColors.PrimaryGreenDeep else HealthColors.TextSecondary,
                                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                    )
                                }
                            }
                            Spacer(Modifier.height(3.dp))
                            Text(
                                text = "$startStr 开始 · 持续 ${FormatUtils.fmt1(hours)} 小时",
                                fontSize = 12.sp,
                                color = HealthColors.TextSecondary
                            )
                        }
                        IconButton(onClick = { viewModel.deleteHistorySession(session.id) }, modifier = Modifier.size(28.dp)) {
                            Icon(AppIcons.DeleteOutline, contentDescription = "删除", tint = HealthColors.TextMuted, modifier = Modifier.size(18.dp))
                        }
                    }
                }
            }
        }

        item { Spacer(Modifier.height(80.dp)) }
    }

    if (showPlanSheet) {
        FastingPlanPickerSheet(
            currentPlan = state.selectedPlan,
            currentCustomHours = state.customHours,
            onSelect = { plan, customH ->
                viewModel.selectPlan(plan, customH)
                showPlanSheet = false
            },
            onDismiss = { showPlanSheet = false }
        )
    }

    if (showGuideDialog) {
        AlertDialog(
            onDismissRequest = { showGuideDialog = false },
            title = { Text("什么是轻断食？", fontWeight = FontWeight.Bold) },
            text = {
                Text(
                    "间歇性轻断食（如经典的 16-8 模式）通过限定每日进食窗口，帮助降低胰岛素波动并在禁食 12 小时后加速脂肪氧化。\n\n" +
                        "禁食期间建议充足饮用白开水、淡茶或无糖黑咖啡；进食窗口内注重优质蛋白、复合碳水与高纤维蔬菜均衡摄入，保持温和热量缺口即可。"
                )
            },
            confirmButton = {
                TextButton(onClick = { showGuideDialog = false }) { Text("知道了") }
            }
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun FastingPlanPickerSheet(
    currentPlan: FastingPlan,
    currentCustomHours: Int,
    onSelect: (FastingPlan, Int) -> Unit,
    onDismiss: () -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var customHours by remember { mutableIntStateOf(currentCustomHours) }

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
                .padding(horizontal = 20.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Text("选择轻断食方案", fontSize = 18.sp, fontWeight = FontWeight.Bold, color = HealthColors.TextPrimary)
            FastingPlan.entries.filter { it != FastingPlan.CUSTOM }.forEach { plan ->
                val active = currentPlan == plan
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = if (active) HealthColors.SoftGreenBg else Color.White,
                    border = BorderStroke(1.dp, if (active) HealthColors.PrimaryGreen else HealthColors.CardBorder),
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(16.dp))
                        .clickable { onSelect(plan, customHours) }
                ) {
                    Row(
                        modifier = Modifier.padding(14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "${plan.code}（禁食${plan.fastingHours}h / 进食${plan.eatingHours}h）",
                                fontSize = 15.sp,
                                fontWeight = FontWeight.Bold,
                                color = HealthColors.TextPrimary
                            )
                            Text(plan.description, fontSize = 12.sp, color = HealthColors.TextSecondary)
                        }
                        if (active) {
                            Icon(Icons.Rounded.CheckCircle, contentDescription = null, tint = HealthColors.PrimaryGreen)
                        }
                    }
                }
            }

            // Custom hours slider card
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = Color.White,
                border = BorderStroke(1.dp, HealthColors.CardBorder),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(14.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text("自定义禁食时长", fontSize = 14.sp, fontWeight = FontWeight.Bold)
                        Text("${customHours} 小时", fontSize = 14.sp, fontWeight = FontWeight.Bold, color = HealthColors.PrimaryGreen)
                    }
                    Slider(
                        value = customHours.toFloat(),
                        onValueChange = { customHours = it.roundToInt() },
                        valueRange = 8f..24f,
                        colors = SliderDefaults.colors(
                            thumbColor = HealthColors.PrimaryGreen,
                            activeTrackColor = HealthColors.PrimaryGreen
                        )
                    )
                    Button(
                        onClick = { onSelect(FastingPlan.CUSTOM, customHours) },
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(20.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = HealthColors.PrimaryGreen)
                    ) {
                        Text("使用自定义 ${customHours} 小时方案", color = Color.White)
                    }
                }
            }
            Spacer(Modifier.height(8.dp))
        }
    }
}
