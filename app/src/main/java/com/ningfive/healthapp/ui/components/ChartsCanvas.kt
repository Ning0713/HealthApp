package com.ningfive.healthapp.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.ningfive.healthapp.domain.calculator.CalorieHeatmapLevel
import com.ningfive.healthapp.domain.calculator.ExerciseAndFastingCalculator
import com.ningfive.healthapp.domain.calculator.FastingProgressSnapshot
import com.ningfive.healthapp.ui.theme.FormatUtils
import com.ningfive.healthapp.ui.theme.HealthCard
import com.ningfive.healthapp.ui.theme.HealthColors
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt
import kotlin.math.sin

/**
 * ShiKaKa-inspired two-tone day/night circular fasting clock & active countdown gauge.
 */
@Composable
fun FastingClockGauge(
    fastingHours: Int,
    activeProgress: FastingProgressSnapshot?,
    modifier: Modifier = Modifier
) {
    Box(
        modifier = modifier.size(240.dp),
        contentAlignment = Alignment.Center
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val stroke = 26.dp.toPx()
            val arcSize = Size(size.width - stroke, size.height - stroke)
            val topLeft = Offset(stroke / 2f, stroke / 2f)
            val center = Offset(size.width / 2f, size.height / 2f)

            if (activeProgress == null) {
                // Idle two-tone day/night split ring
                val fastingSweep = (fastingHours.coerceIn(1, 23) / 24f) * 360f
                val eatingSweep = 360f - fastingSweep

                drawArc(
                    color = HealthColors.FastingSage,
                    startAngle = -90f,
                    sweepAngle = fastingSweep - 3f,
                    useCenter = false,
                    topLeft = topLeft,
                    size = arcSize,
                    style = Stroke(width = stroke, cap = StrokeCap.Butt)
                )
                drawArc(
                    color = HealthColors.HeaderMintGreen,
                    startAngle = -90f + fastingSweep,
                    sweepAngle = eatingSweep - 3f,
                    useCenter = false,
                    topLeft = topLeft,
                    size = arcSize,
                    style = Stroke(width = stroke, cap = StrokeCap.Butt)
                )

                // Minimalist inner clock ticks & hands
                val innerR = (size.minDimension / 2f) - stroke - 12.dp.toPx()
                for (i in 0..3) {
                    val rad = Math.toRadians(i * 90.0)
                    val p1 = Offset(
                        center.x + (innerR - 9.dp.toPx()) * cos(rad).toFloat(),
                        center.y + (innerR - 9.dp.toPx()) * sin(rad).toFloat()
                    )
                    val p2 = Offset(
                        center.x + innerR * cos(rad).toFloat(),
                        center.y + innerR * sin(rad).toFloat()
                    )
                    drawLine(HealthColors.HeaderMintGreen, p1, p2, strokeWidth = 3.dp.toPx(), cap = StrokeCap.Round)
                }
                // Clock hands
                drawLine(
                    HealthColors.HeaderMintGreen,
                    center,
                    Offset(center.x, center.y - innerR * 0.62f),
                    strokeWidth = 4.dp.toPx(),
                    cap = StrokeCap.Round
                )
                drawLine(
                    HealthColors.HeaderMintGreen,
                    center,
                    Offset(center.x + innerR * 0.45f, center.y + innerR * 0.28f),
                    strokeWidth = 4.dp.toPx(),
                    cap = StrokeCap.Round
                )
                drawCircle(HealthColors.HeaderMintGreen, radius = 5.dp.toPx(), center = center)
            } else {
                // Active countdown arc with smooth sweep
                drawArc(
                    color = HealthColors.SoftGreenBg,
                    startAngle = -90f,
                    sweepAngle = 360f,
                    useCenter = false,
                    topLeft = topLeft,
                    size = arcSize,
                    style = Stroke(width = stroke)
                )
                val sweep = (activeProgress.progressFraction * 360f).coerceIn(4f, 360f)
                drawArc(
                    brush = Brush.sweepGradient(
                        listOf(
                            HealthColors.PrimaryGreenSoft,
                            HealthColors.PrimaryGreen,
                            HealthColors.PrimaryGreenDeep
                        )
                    ),
                    startAngle = -90f,
                    sweepAngle = sweep,
                    useCenter = false,
                    topLeft = topLeft,
                    size = arcSize,
                    style = Stroke(width = stroke, cap = StrokeCap.Round)
                )

                // Progress knob dot
                val endRad = Math.toRadians((-90f + sweep).toDouble())
                val ringR = (size.minDimension - stroke) / 2f
                val knobCenter = Offset(
                    center.x + ringR * cos(endRad).toFloat(),
                    center.y + ringR * sin(endRad).toFloat()
                )
                drawCircle(Color.White, radius = 8.dp.toPx(), center = knobCenter)
                drawCircle(HealthColors.PrimaryGreenDeep, radius = 4.dp.toPx(), center = knobCenter)
            }
        }

        if (activeProgress != null) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text(
                    text = if (activeProgress.isGoalReached) "已达成目标" else "已断食",
                    fontSize = 12.sp,
                    color = HealthColors.PrimaryGreenDeep,
                    fontWeight = FontWeight.Medium
                )
                Spacer(Modifier.height(4.dp))
                Text(
                    text = ExerciseAndFastingCalculator.formatDurationHms(activeProgress.elapsedMillis),
                    fontSize = 30.sp,
                    fontWeight = FontWeight.Bold,
                    color = HealthColors.TextPrimary
                )
                Spacer(Modifier.height(4.dp))
                Text(
                    text = if (activeProgress.isGoalReached) {
                        "可随时结束进入进食期"
                    } else {
                        "剩余 ${ExerciseAndFastingCalculator.formatDurationHms(activeProgress.remainingMillis)}"
                    },
                    fontSize = 12.sp,
                    color = HealthColors.TextSecondary
                )
            }
        }
    }
}

data class TrendPoint(
    val date: LocalDate,
    val value: Float
)

/**
 * ShiKaKa-inspired dashed-grid metric trend line chart with interactive selection
 * and green pill value callout badge.
 */
@Composable
fun BodyTrendChartCanvas(
    points: List<TrendPoint>,
    unit: String,
    targetValue: Float? = null,
    modifier: Modifier = Modifier
) {
    if (points.isEmpty()) {
        Box(
            modifier = modifier
                .fillMaxWidth()
                .height(170.dp),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = "暂无该周期记录，点击右上角 + 添加首条数据",
                fontSize = 13.sp,
                color = HealthColors.TextMuted
            )
        }
        return
    }

    var selectedIndex by remember(points) { mutableIntStateOf(points.lastIndex) }
    val safeIndex = selectedIndex.coerceIn(0, points.lastIndex)
    val selectedPoint = points[safeIndex]

    Column(modifier = modifier.fillMaxWidth()) {
        // Selected point pill summary
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = HealthColors.PrimaryGreen
            ) {
                Text(
                    text = "${FormatUtils.fmt1(selectedPoint.value)} $unit · ${
                        selectedPoint.date.format(DateTimeFormatter.ofPattern("M/d"))
                    }",
                    color = Color.White,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.SemiBold,
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                )
            }
            if (targetValue != null) {
                Text(
                    text = "目标线 ${FormatUtils.fmt1(targetValue)} $unit",
                    fontSize = 11.sp,
                    color = HealthColors.TextMuted
                )
            }
        }

        Spacer(Modifier.height(10.dp))

        Canvas(
            modifier = Modifier
                .fillMaxWidth()
                .height(160.dp)
        ) {
            val leftPad = 14.dp.toPx()
            val rightPad = 14.dp.toPx()
            val topPad = 16.dp.toPx()
            val bottomPad = 18.dp.toPx()
            val chartW = (size.width - leftPad - rightPad).coerceAtLeast(1f)
            val chartH = (size.height - topPad - bottomPad).coerceAtLeast(1f)

            val allVals = points.map { it.value } + listOfNotNull(targetValue)
            val rawMin = allVals.minOrNull() ?: 0f
            val rawMax = allVals.maxOrNull() ?: 100f
            val span = max(2f, (rawMax - rawMin) * 1.3f)
            val minV = rawMin - span * 0.15f
            val maxV = minV + span

            // Horizontal dashed grid lines
            val dash = PathEffect.dashPathEffect(floatArrayOf(10f, 10f))
            for (i in 0..4) {
                val y = topPad + (chartH / 4f) * i
                drawLine(
                    color = Color(0xFFE4ECE6),
                    start = Offset(leftPad, y),
                    end = Offset(size.width - rightPad, y),
                    strokeWidth = 1.dp.toPx(),
                    pathEffect = dash
                )
            }

            // Optional target dashed line
            if (targetValue != null) {
                val ty = topPad + chartH * (1f - ((targetValue - minV) / (maxV - minV)).coerceIn(0f, 1f))
                drawLine(
                    color = HealthColors.PrimaryGreen.copy(alpha = 0.45f),
                    start = Offset(leftPad, ty),
                    end = Offset(size.width - rightPad, ty),
                    strokeWidth = 1.5.dp.toPx(),
                    pathEffect = PathEffect.dashPathEffect(floatArrayOf(14f, 8f))
                )
            }

            val coords = points.mapIndexed { i, pt ->
                val x = if (points.size == 1) {
                    leftPad + chartW * 0.15f
                } else {
                    leftPad + (chartW * i / (points.size - 1).toFloat())
                }
                val y = topPad + chartH * (1f - ((pt.value - minV) / (maxV - minV)).coerceIn(0f, 1f))
                Offset(x, y)
            }

            if (coords.size >= 2) {
                val fillPath = Path().apply {
                    moveTo(coords.first().x, topPad + chartH)
                    coords.forEach { lineTo(it.x, it.y) }
                    lineTo(coords.last().x, topPad + chartH)
                    close()
                }
                drawPath(
                    path = fillPath,
                    brush = Brush.verticalGradient(
                        listOf(
                            HealthColors.PrimaryGreen.copy(alpha = 0.22f),
                            HealthColors.PrimaryGreen.copy(alpha = 0.01f)
                        ),
                        startY = topPad,
                        endY = topPad + chartH
                    )
                )

                val linePath = Path().apply {
                    moveTo(coords.first().x, coords.first().y)
                    for (i in 1 until coords.size) {
                        val prev = coords[i - 1]
                        val curr = coords[i]
                        val midX = (prev.x + curr.x) / 2f
                        cubicTo(midX, prev.y, midX, curr.y, curr.x, curr.y)
                    }
                }
                drawPath(
                    path = linePath,
                    color = HealthColors.PrimaryGreen,
                    style = Stroke(width = 2.5.dp.toPx(), cap = StrokeCap.Round)
                )
            }

            coords.forEachIndexed { idx, c ->
                val isSel = idx == safeIndex
                if (isSel) {
                    drawCircle(HealthColors.PrimaryGreen.copy(alpha = 0.20f), radius = 9.dp.toPx(), center = c)
                }
                drawCircle(Color.White, radius = 5.dp.toPx(), center = c)
                drawCircle(HealthColors.PrimaryGreen, radius = 3.5.dp.toPx(), center = c)
            }
        }

        // Bottom interactive date chips (up to 6 evenly sampled for easy tap)
        val step = max(1, points.size / 6)
        val shownIndices = points.indices.filter { it % step == 0 || it == points.lastIndex }.distinct()
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            shownIndices.forEach { idx ->
                val isSel = idx == safeIndex
                Text(
                    text = points[idx].date.format(DateTimeFormatter.ofPattern("M/d")),
                    fontSize = 11.sp,
                    fontWeight = if (isSel) FontWeight.Bold else FontWeight.Normal,
                    color = if (isSel) HealthColors.PrimaryGreenDeep else HealthColors.TextMuted,
                    modifier = Modifier
                        .clip(RoundedCornerShape(6.dp))
                        .clickable { selectedIndex = idx }
                        .padding(horizontal = 4.dp, vertical = 2.dp)
                )
            }
        }
    }
}

data class HeatmapDayCell(
    val date: LocalDate,
    val color: Color,
    val summaryText: String
)

/**
 * ShiKaKa-inspired Statistics card featuring a centered laurel-wreath count badge
 * and a 12-week x 7-day GitHub-style calendar heatmap with tap-to-inspect details.
 */
@Composable
fun LaurelHeatmapCard(
    title: String,
    subtitle: String,
    count: Int,
    countLabel: String,
    accentColor: Color,
    cells: List<HeatmapDayCell>,
    legendItems: List<Pair<String, Color>>,
    modifier: Modifier = Modifier
) {
    var selectedCell by remember(cells) { mutableIntStateOf(-1) }

    HealthCard(modifier = modifier) {
        Text(
            text = title,
            fontSize = 16.sp,
            fontWeight = FontWeight.Bold,
            color = HealthColors.TextPrimary
        )
        Spacer(Modifier.height(2.dp))
        Text(
            text = subtitle,
            fontSize = 12.sp,
            color = HealthColors.TextSecondary
        )

        Spacer(Modifier.height(14.dp))

        // Centered laurel-style count badge
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.Center,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text("🌿", fontSize = 20.sp)
            Spacer(Modifier.width(12.dp))
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text(
                    text = count.toString(),
                    fontSize = 32.sp,
                    fontWeight = FontWeight.Bold,
                    color = accentColor
                )
                Text(
                    text = countLabel,
                    fontSize = 12.sp,
                    color = HealthColors.TextSecondary
                )
            }
            Spacer(Modifier.width(12.dp))
            Text("🌿", fontSize = 20.sp)
        }

        Spacer(Modifier.height(14.dp))

        // 12 columns (weeks) x 7 rows (Mon..Sun)
        val weeks = cells.chunked(7)
        // Month label row
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            var lastMonth = -1
            weeks.forEach { week ->
                val m = week.firstOrNull()?.date?.monthValue ?: -1
                val show = m != lastMonth && m > 0
                if (show) lastMonth = m
                Box(modifier = Modifier.weight(1f), contentAlignment = Alignment.CenterStart) {
                    if (show) {
                        Text(
                            text = "${m}月",
                            fontSize = 10.sp,
                            color = HealthColors.TextMuted
                        )
                    }
                }
            }
        }

        Spacer(Modifier.height(4.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            weeks.forEachIndexed { wIdx, week ->
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    week.forEachIndexed { dIdx, cell ->
                        val flatIdx = wIdx * 7 + dIdx
                        val isSel = flatIdx == selectedCell
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(18.dp)
                                .clip(RoundedCornerShape(4.dp))
                                .background(cell.color)
                                .clickable { selectedCell = if (isSel) -1 else flatIdx }
                        )
                    }
                }
            }
        }

        if (selectedCell in cells.indices) {
            Spacer(Modifier.height(10.dp))
            val info = cells[selectedCell]
            Surface(
                shape = RoundedCornerShape(10.dp),
                color = HealthColors.SoftGreenBg,
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(
                    text = "${info.date.format(DateTimeFormatter.ofPattern("yyyy-MM-dd"))} · ${info.summaryText}",
                    fontSize = 12.sp,
                    color = HealthColors.TextPrimary,
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
                )
            }
        }

        Spacer(Modifier.height(10.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.End,
            verticalAlignment = Alignment.CenterVertically
        ) {
            legendItems.forEach { (label, color) ->
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.padding(start = 10.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(10.dp)
                            .clip(RoundedCornerShape(2.dp))
                            .background(color)
                    )
                    Spacer(Modifier.width(4.dp))
                    Text(label, fontSize = 10.sp, color = HealthColors.TextMuted)
                }
            }
        }
    }
}

data class DailyBarPoint(
    val label: String,
    val intakeKcal: Float,
    val burnKcal: Float
)

@Composable
fun CalorieBarChartCard(
    title: String,
    points: List<DailyBarPoint>,
    dailyBudget: Int,
    modifier: Modifier = Modifier
) {
    HealthCard(modifier = modifier) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = title,
                fontSize = 16.sp,
                fontWeight = FontWeight.Bold,
                color = HealthColors.TextPrimary
            )
            Text(
                text = "虚线为预算 $dailyBudget 千卡",
                fontSize = 11.sp,
                color = HealthColors.TextMuted
            )
        }
        Spacer(Modifier.height(14.dp))

        if (points.isEmpty()) {
            Text("暂无数据", fontSize = 13.sp, color = HealthColors.TextMuted)
            return@HealthCard
        }

        val maxVal = maxOf(
            dailyBudget.toFloat() * 1.15f,
            points.maxOfOrNull { max(it.intakeKcal, it.burnKcal) } ?: 1f,
            100f
        )

        Canvas(
            modifier = Modifier
                .fillMaxWidth()
                .height(150.dp)
        ) {
            val h = size.height - 10.dp.toPx()
            val slotW = size.width / points.size.toFloat()
            val barW = min(14.dp.toPx(), slotW * 0.42f)

            val budgetY = h * (1f - (dailyBudget / maxVal).coerceIn(0f, 1f))
            drawLine(
                color = HealthColors.StatusOrange.copy(alpha = 0.65f),
                start = Offset(0f, budgetY),
                end = Offset(size.width, budgetY),
                strokeWidth = 1.5.dp.toPx(),
                pathEffect = PathEffect.dashPathEffect(floatArrayOf(10f, 8f))
            )

            points.forEachIndexed { idx, pt ->
                val centerX = slotW * idx + slotW / 2f
                val intakeH = (pt.intakeKcal / maxVal).coerceIn(0f, 1f) * h
                if (intakeH > 0f) {
                    val color = if (pt.intakeKcal > dailyBudget * 1.15f) {
                        HealthColors.StatusRed
                    } else {
                        HealthColors.PrimaryGreen
                    }
                    drawRoundRect(
                        color = color,
                        topLeft = Offset(centerX - barW / 2f, h - intakeH),
                        size = Size(barW, intakeH),
                        cornerRadius = CornerRadius(6.dp.toPx(), 6.dp.toPx())
                    )
                }
                val burnH = (pt.burnKcal / maxVal).coerceIn(0f, 1f) * h
                if (burnH > 0f) {
                    drawRoundRect(
                        color = HealthColors.WaterBlue,
                        topLeft = Offset(centerX + barW * 0.1f, h - burnH),
                        size = Size(barW * 0.55f, burnH),
                        cornerRadius = CornerRadius(4.dp.toPx(), 4.dp.toPx())
                    )
                }
            }
        }

        Spacer(Modifier.height(6.dp))
        val step = max(1, points.size / 7)
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            points.forEachIndexed { idx, pt ->
                if (idx % step == 0 || idx == points.lastIndex) {
                    Text(pt.label, fontSize = 10.sp, color = HealthColors.TextMuted)
                }
            }
        }

        Spacer(Modifier.height(8.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(14.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.size(8.dp).clip(RoundedCornerShape(2.dp)).background(HealthColors.PrimaryGreen))
                Spacer(Modifier.width(4.dp))
                Text("饮食摄入", fontSize = 11.sp, color = HealthColors.TextSecondary)
            }
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.size(8.dp).clip(RoundedCornerShape(2.dp)).background(HealthColors.WaterBlue))
                Spacer(Modifier.width(4.dp))
                Text("运动消耗", fontSize = 11.sp, color = HealthColors.TextSecondary)
            }
        }
    }
}

fun heatmapColorForLevel(level: CalorieHeatmapLevel): Color = when (level) {
    CalorieHeatmapLevel.NONE -> HealthColors.HeatmapEmpty
    CalorieHeatmapLevel.OPTIMAL -> HealthColors.StatusGreen
    CalorieHeatmapLevel.SLIGHT_OFF -> HealthColors.StatusYellow
    CalorieHeatmapLevel.OVER -> HealthColors.StatusRed
}

fun exerciseHeatmapColorForTier(tier: Int): Color = when (tier) {
    0 -> HealthColors.HeatmapEmpty
    1 -> Color(0xFFC8E0FD)
    2 -> Color(0xFF93C1FA)
    3 -> Color(0xFF5A9BFF)
    else -> Color(0xFF2B73E6)
}
