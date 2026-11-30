package com.ningfive.healthapp.ui.screen.stats

import com.ningfive.healthapp.ui.theme.AppIcons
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.ningfive.healthapp.ui.components.CalorieBarChartCard
import com.ningfive.healthapp.ui.components.LaurelHeatmapCard
import com.ningfive.healthapp.ui.components.NutritionStructureCard
import com.ningfive.healthapp.ui.theme.FormatUtils
import com.ningfive.healthapp.ui.theme.HealthCard
import com.ningfive.healthapp.ui.theme.HealthColors

@Composable
fun StatsScreen(viewModel: StatsViewModel) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(HealthColors.PageBg)
            .statusBarsPadding(),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // Header + Period Segmented Bar
        item(key = "header") {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text("数据统计", fontSize = 22.sp, fontWeight = FontWeight.Bold, color = HealthColors.TextPrimary)
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = HealthColors.SegmentedBg,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(modifier = Modifier.padding(3.dp)) {
                        StatsPeriod.entries.forEach { p ->
                            val active = state.period == p
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .clip(RoundedCornerShape(11.dp))
                                    .background(if (active) Color.White else Color.Transparent)
                                    .clickable { viewModel.selectPeriod(p) }
                                    .padding(vertical = 8.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = p.label,
                                    fontSize = 13.sp,
                                    fontWeight = if (active) FontWeight.Bold else FontWeight.Normal,
                                    color = if (active) HealthColors.PrimaryGreenDeep else HealthColors.TextSecondary
                                )
                            }
                        }
                    }
                }
            }
        }

        // Top Dual Summary Badges (matching ShiKaKa s_stats_real.png)
        item(key = "dual_badges") {
            HealthCard {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceEvenly,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Box(
                            modifier = Modifier
                                .size(44.dp)
                                .clip(CircleShape)
                                .background(HealthColors.SoftGreenBg),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(AppIcons.Restaurant, contentDescription = null, tint = HealthColors.PrimaryGreen)
                        }
                        Spacer(Modifier.width(10.dp))
                        Column {
                            Text("已记录饮食", fontSize = 12.sp, color = HealthColors.TextSecondary)
                            Row(verticalAlignment = Alignment.Bottom) {
                                Text(
                                    text = state.totalFoodDaysAllTime.toString(),
                                    fontSize = 26.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = HealthColors.PrimaryGreen
                                )
                                Text(" 天", fontSize = 12.sp, color = HealthColors.TextSecondary, modifier = Modifier.padding(bottom = 3.dp))
                            }
                        }
                    }

                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Box(
                            modifier = Modifier
                                .size(44.dp)
                                .clip(CircleShape)
                                .background(HealthColors.WaterSoftBg),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(AppIcons.DirectionsRun, contentDescription = null, tint = HealthColors.ExerciseBlue)
                        }
                        Spacer(Modifier.width(10.dp))
                        Column {
                            Text("已累计运动", fontSize = 12.sp, color = HealthColors.TextSecondary)
                            Row(verticalAlignment = Alignment.Bottom) {
                                Text(
                                    text = state.totalExerciseDaysAllTime.toString(),
                                    fontSize = 26.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = HealthColors.ExerciseBlue
                                )
                                Text(" 天", fontSize = 12.sp, color = HealthColors.TextSecondary, modifier = Modifier.padding(bottom = 3.dp))
                            }
                        }
                    }
                }
            }
        }

        // Calorie Heatmap Card (ShiKaKa signature)
        item(key = "calorie_heatmap") {
            LaurelHeatmapCard(
                title = "热量记录",
                subtitle = "查询每天的热量达标情况（80%~105%为绿，偏离为黄，>120%为红）",
                count = state.periodFoodDays,
                countLabel = "${state.period.label}已记录/天",
                accentColor = HealthColors.PrimaryGreen,
                cells = state.calorieHeatmapCells,
                legendItems = listOf(
                    "未记录" to HealthColors.HeatmapEmpty,
                    "达标" to HealthColors.StatusGreen,
                    "偏离" to HealthColors.StatusYellow,
                    "超标" to HealthColors.StatusRed
                )
            )
        }

        // Exercise Heatmap Card (ShiKaKa signature)
        item(key = "exercise_heatmap") {
            LaurelHeatmapCard(
                title = "运动记录",
                subtitle = "查询每天的运动热量消耗（含小米运动健康同步记录）",
                count = state.periodExerciseDays,
                countLabel = "${state.period.label}已运动/天",
                accentColor = HealthColors.ExerciseBlue,
                cells = state.exerciseHeatmapCells,
                legendItems = listOf(
                    "无" to HealthColors.HeatmapEmpty,
                    "轻度" to Color(0xFFC8E0FD),
                    "中度" to Color(0xFF5A9BFF),
                    "高强度" to Color(0xFF2B73E6)
                )
            )
        }

        // Calorie Intake vs Burn Bar Chart + Period Averages
        item(key = "bar_chart") {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                CalorieBarChartCard(
                    title = "近期每日热量收支趋势",
                    points = state.barChartPoints,
                    dailyBudget = state.dailyBudget
                )
                HealthCard(contentPadding = 14.dp) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceEvenly
                    ) {
                        StatMiniItem("日均摄入", "${FormatUtils.fmt1(state.avgIntakeKcal)} 千卡", HealthColors.PrimaryGreen)
                        StatMiniItem("运动日均消耗", "${FormatUtils.fmt1(state.avgBurnKcal)} 千卡", HealthColors.WaterBlue)
                        StatMiniItem("日均净热量", "${FormatUtils.fmt1(state.avgNetKcal)} 千卡", HealthColors.TextPrimary)
                    }
                }
            }
        }

        // 6-Dimension Period Average Nutrition Structure (Mi Fitness style)
        item(key = "nutrition_structure") {
            NutritionStructureCard(
                title = "周期日均饮食结构（6 维）",
                subtitle = "${state.period.label}已记录饮食日均值对比参考区间",
                totalCalories = state.avgNutritionTotals.calories,
                breakdown = state.avgNutritionBreakdown
            )
        }

        // Water & Fasting summary
        item(key = "water_fasting") {
            HealthCard {
                Text("饮水与轻断食达标统计", fontSize = 16.sp, fontWeight = FontWeight.Bold, color = HealthColors.TextPrimary)
                Spacer(Modifier.height(12.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = HealthColors.WaterSoftBg,
                        modifier = Modifier.weight(1f)
                    ) {
                        Column(modifier = Modifier.padding(14.dp)) {
                            Icon(AppIcons.LocalDrink, contentDescription = null, tint = HealthColors.WaterBlue, modifier = Modifier.size(20.dp))
                            Spacer(Modifier.height(6.dp))
                            Text("${state.avgWaterMl} ml", fontSize = 20.sp, fontWeight = FontWeight.Bold, color = HealthColors.WaterBlue)
                            Text("日均饮水 · 达标 ${state.waterGoalHitDays} 天", fontSize = 11.sp, color = HealthColors.TextSecondary)
                        }
                    }
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = HealthColors.SoftGreenBg,
                        modifier = Modifier.weight(1f)
                    ) {
                        Column(modifier = Modifier.padding(14.dp)) {
                            Icon(AppIcons.Timer, contentDescription = null, tint = HealthColors.PrimaryGreen, modifier = Modifier.size(20.dp))
                            Spacer(Modifier.height(6.dp))
                            Text("${state.fastingCompletedInPeriod} 次", fontSize = 20.sp, fontWeight = FontWeight.Bold, color = HealthColors.PrimaryGreenDeep)
                            Text("${state.period.label}轻断食达标", fontSize = 11.sp, color = HealthColors.TextSecondary)
                        }
                    }
                }
            }
        }

        item { Spacer(Modifier.height(80.dp)) }
    }
}

@Composable
private fun StatMiniItem(label: String, value: String, color: Color) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(value, fontSize = 15.sp, fontWeight = FontWeight.Bold, color = color)
        Spacer(Modifier.height(2.dp))
        Text(label, fontSize = 11.sp, color = HealthColors.TextSecondary)
    }
}
