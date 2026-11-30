package com.ningfive.healthapp.ui.components

import com.ningfive.healthapp.ui.theme.AppIcons
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.ningfive.healthapp.ui.theme.HealthColors
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import kotlin.math.roundToInt

data class WeekDaySummary(
    val date: LocalDate,
    val calories: Float
)

/**
 * ShiKaKa-inspired mint-green header with a 7-day mini floating pill calorie chart
 * integrated directly above each day number.
 */
@Composable
fun WeeklyCalorieHeader(
    selectedDate: LocalDate,
    weekDays: List<WeekDaySummary>,
    dailyBudget: Int,
    onSelectDate: (LocalDate) -> Unit,
    onShiftWeek: (Int) -> Unit,
    onJumpToday: () -> Unit,
    onShareDaily: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    val today = LocalDate.now()
    val monthTitle = selectedDate.format(DateTimeFormatter.ofPattern("yyyy年M月"))

    Box(
        modifier = modifier
            .fillMaxWidth()
            .background(
                Brush.verticalGradient(
                    colors = listOf(
                        HealthColors.HeaderMintGreen,
                        Color(0xFF539E66)
                    )
                )
            )
    ) {
        // Subtle doodle-like decorative rings in header background
        Canvas(modifier = Modifier.matchParentSize()) {
            val tint = Color.White.copy(alpha = 0.06f)
            drawCircle(tint, radius = 90.dp.toPx(), center = Offset(size.width * 0.15f, size.height * 0.35f), style = Stroke(4.dp.toPx()))
            drawCircle(tint, radius = 60.dp.toPx(), center = Offset(size.width * 0.85f, size.height * 0.25f), style = Stroke(3.dp.toPx()))
            drawCircle(tint, radius = 120.dp.toPx(), center = Offset(size.width * 0.55f, size.height * 0.95f), style = Stroke(4.dp.toPx()))
        }

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .statusBarsPadding()
                .padding(horizontal = 16.dp, vertical = 12.dp)
        ) {
            // Top bar: brand + month + week nav
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = AppIcons.Eco,
                        contentDescription = null,
                        tint = Color.White,
                        modifier = Modifier.size(22.dp)
                    )
                    Spacer(Modifier.width(6.dp))
                    Text(
                        text = "轻卡健康",
                        color = Color.White,
                        fontSize = 19.sp,
                        fontWeight = FontWeight.Bold
                    )
                    Spacer(Modifier.width(10.dp))
                    Text(
                        text = monthTitle,
                        color = Color.White.copy(alpha = 0.85f),
                        fontSize = 13.sp
                    )
                }

                Row(verticalAlignment = Alignment.CenterVertically) {
                    if (selectedDate != today) {
                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = Color.White.copy(alpha = 0.22f),
                            modifier = Modifier
                                .clip(RoundedCornerShape(14.dp))
                                .clickable { onJumpToday() }
                        ) {
                            Text(
                                text = "回今天",
                                color = Color.White,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Medium,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                            )
                        }
                        Spacer(Modifier.width(4.dp))
                    }
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = Color.White.copy(alpha = 0.22f),
                        modifier = Modifier
                            .clip(RoundedCornerShape(14.dp))
                            .clickable { onShareDaily() }
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = AppIcons.Share,
                                contentDescription = "分享今日打卡",
                                tint = Color.White,
                                modifier = Modifier.size(14.dp)
                            )
                            Spacer(Modifier.width(4.dp))
                            Text(
                                text = "分享",
                                color = Color.White,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Medium
                            )
                        }
                    }
                    Spacer(Modifier.width(2.dp))
                    IconButton(
                        onClick = { onShiftWeek(-1) },
                        modifier = Modifier.size(32.dp)
                    ) {
                        Icon(
                            imageVector = AppIcons.ChevronLeft,
                            contentDescription = "上一周",
                            tint = Color.White
                        )
                    }
                    IconButton(
                        onClick = { onShiftWeek(1) },
                        modifier = Modifier.size(32.dp)
                    ) {
                        Icon(
                            imageVector = AppIcons.ChevronRight,
                            contentDescription = "下一周",
                            tint = Color.White
                        )
                    }
                }
            }

            Spacer(Modifier.height(10.dp))

            // 7-day strip with inline floating white pill bars
            val maxBarKcal = maxOf(
                dailyBudget.toFloat(),
                weekDays.maxOfOrNull { it.calories } ?: 0f,
                1f
            )
            val weekLabels = listOf("一", "二", "三", "四", "五", "六", "日")

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Bottom
            ) {
                weekDays.forEach { day ->
                    val isSelected = day.date == selectedDate
                    val isToday = day.date == today
                    val barFraction = (day.calories / maxBarKcal).coerceIn(0f, 1f)
                    val barHeightDp = if (day.calories > 0f) (12f + 26f * barFraction).dp else 0.dp

                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(12.dp))
                            .clickable { onSelectDate(day.date) }
                            .padding(vertical = 4.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Box(
                            modifier = Modifier.height(54.dp),
                            contentAlignment = Alignment.BottomCenter
                        ) {
                            if (day.calories > 0f) {
                                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                    Text(
                                        text = day.calories.roundToInt().toString(),
                                        color = Color.White.copy(alpha = 0.92f),
                                        fontSize = 10.sp,
                                        fontWeight = FontWeight.Medium
                                    )
                                    Spacer(Modifier.height(3.dp))
                                    Box(
                                        modifier = Modifier
                                            .width(24.dp)
                                            .height(barHeightDp)
                                            .clip(RoundedCornerShape(12.dp))
                                            .background(
                                                Brush.verticalGradient(
                                                    listOf(
                                                        Color.White.copy(alpha = 0.95f),
                                                        Color.White.copy(alpha = 0.72f)
                                                    )
                                                )
                                            )
                                    )
                                }
                            }
                        }

                        Spacer(Modifier.height(6.dp))

                        Box(
                            modifier = Modifier
                                .size(34.dp)
                                .clip(CircleShape)
                                .background(
                                    when {
                                        isSelected -> HealthColors.SelectedDayCircle
                                        isToday -> Color.White.copy(alpha = 0.18f)
                                        else -> Color.Transparent
                                    }
                                ),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = day.date.dayOfMonth.toString(),
                                color = if (isSelected) HealthColors.PrimaryGreenDeep else Color.White,
                                fontSize = 14.sp,
                                fontWeight = if (isSelected || isToday) FontWeight.Bold else FontWeight.Medium
                            )
                        }
                        Spacer(Modifier.height(2.dp))
                        Text(
                            text = weekLabels[(day.date.dayOfWeek.value - 1).coerceIn(0, 6)],
                            color = Color.White.copy(alpha = if (isSelected) 1f else 0.7f),
                            fontSize = 10.sp
                        )
                    }
                }
            }
        }
    }
}
