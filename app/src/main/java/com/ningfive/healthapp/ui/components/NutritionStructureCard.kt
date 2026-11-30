package com.ningfive.healthapp.ui.components

import com.ningfive.healthapp.ui.theme.AppIcons
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.ningfive.healthapp.domain.model.NutritionDimension
import com.ningfive.healthapp.domain.model.NutritionItemBreakdown
import com.ningfive.healthapp.domain.model.NutritionStatus
import com.ningfive.healthapp.ui.theme.FormatUtils
import com.ningfive.healthapp.ui.theme.HealthCard
import com.ningfive.healthapp.ui.theme.HealthColors

/**
 * 6-dimension nutrition structure card inspired by Mi Fitness "热量管理 -> 饮食结构":
 * - Full-width title & subtitle
 * - Dedicated aligned horizontal legend row for 膳食纤维 / 矿物质 / 维生素
 * - 6-color donut ring with center total kcal and symmetrically aligned macro tags
 * - 6 detailed rows (Fat, Carbs, Protein, Dietary Fiber, Minerals, Vitamins)
 *   showing status arrow (偏低/达标/偏高), actual grams, reference range (min~max克), and % share.
 */
@Composable
fun NutritionStructureCard(
    title: String = "饮食结构",
    subtitle: String? = null,
    totalCalories: Float,
    breakdown: List<NutritionItemBreakdown>,
    modifier: Modifier = Modifier
) {
    HealthCard(modifier = modifier) {
        Column(modifier = Modifier.fillMaxWidth()) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                color = HealthColors.TextPrimary
            )
            if (!subtitle.isNullOrBlank()) {
                Spacer(Modifier.height(2.dp))
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = HealthColors.TextSecondary
                )
            }

            Spacer(Modifier.height(10.dp))

            // Dedicated uncramped horizontal legend row matching Mi Fitness alignment
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(14.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                listOf(
                    NutritionDimension.FIBER,
                    NutritionDimension.MINERALS,
                    NutritionDimension.VITAMINS
                ).forEach { dim ->
                    NutritionLegendTag(
                        label = dim.label,
                        color = HealthColors.colorForNutrition(dim)
                    )
                }
            }
        }

        Spacer(Modifier.height(14.dp))

        // Donut ring + cleanly aligned colored macro labels
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(184.dp),
            contentAlignment = Alignment.Center
        ) {
            val totalMass = breakdown.sumOf { it.actualGrams.toDouble() }.toFloat()

            Canvas(modifier = Modifier.size(146.dp)) {
                val strokeWidth = 22.dp.toPx()
                val arcSize = Size(size.width - strokeWidth, size.height - strokeWidth)
                val topLeft = Offset(strokeWidth / 2f, strokeWidth / 2f)

                if (totalMass <= 0.001f) {
                    drawArc(
                        color = HealthColors.SegmentedBg,
                        startAngle = 0f,
                        sweepAngle = 360f,
                        useCenter = false,
                        topLeft = topLeft,
                        size = arcSize,
                        style = Stroke(width = strokeWidth)
                    )
                } else {
                    var startAngle = -90f
                    val gapDegrees = 2.5f
                    val nonZero = breakdown.filter { it.actualGrams > 0f }
                    val totalGap = if (nonZero.size > 1) nonZero.size * gapDegrees else 0f
                    val usableSweep = 360f - totalGap

                    nonZero.forEach { item ->
                        val rawSweep = (item.actualGrams / totalMass) * usableSweep
                        val sweep = rawSweep.coerceAtLeast(1.5f)
                        drawArc(
                            color = HealthColors.colorForNutrition(item.dimension),
                            startAngle = startAngle,
                            sweepAngle = sweep,
                            useCenter = false,
                            topLeft = topLeft,
                            size = arcSize,
                            style = Stroke(width = strokeWidth, cap = StrokeCap.Butt)
                        )
                        startAngle += sweep + (if (nonZero.size > 1) gapDegrees else 0f)
                    }
                }
            }

            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text(
                    text = FormatUtils.fmtKcal(totalCalories),
                    fontSize = 26.sp,
                    fontWeight = FontWeight.Bold,
                    color = HealthColors.TextPrimary
                )
                Text(
                    text = "总摄入 (千卡)",
                    fontSize = 11.sp,
                    color = HealthColors.TextSecondary
                )
            }

            // Symmetrically aligned colored macro labels with zero clipping/wrapping
            NutritionLegendTag(
                label = NutritionDimension.FAT.label,
                color = HealthColors.colorForNutrition(NutritionDimension.FAT),
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(top = 12.dp, end = 4.dp)
            )
            NutritionLegendTag(
                label = NutritionDimension.PROTEIN.label,
                color = HealthColors.colorForNutrition(NutritionDimension.PROTEIN),
                modifier = Modifier
                    .align(Alignment.CenterStart)
                    .padding(start = 4.dp)
            )
            NutritionLegendTag(
                label = NutritionDimension.CARBS.label,
                color = HealthColors.colorForNutrition(NutritionDimension.CARBS),
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .padding(bottom = 10.dp, end = 4.dp)
            )
        }

        Spacer(Modifier.height(12.dp))
        HorizontalDivider(color = HealthColors.SubtleDivider)
        Spacer(Modifier.height(6.dp))

        // 6 detailed rows
        breakdown.forEachIndexed { idx, item ->
            NutritionBreakdownRow(item = item)
            if (idx < breakdown.lastIndex) {
                HorizontalDivider(
                    color = HealthColors.SubtleDivider,
                    modifier = Modifier.padding(vertical = 8.dp)
                )
            }
        }
    }
}

@Composable
private fun NutritionLegendTag(
    label: String,
    color: Color,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .width(3.5.dp)
                .height(11.dp)
                .clip(RoundedCornerShape(2.dp))
                .background(color)
        )
        Spacer(Modifier.width(5.dp))
        Text(
            text = label,
            fontSize = 12.sp,
            color = HealthColors.TextSecondary,
            maxLines = 1,
            softWrap = false
        )
    }
}

@Composable
private fun NutritionBreakdownRow(item: NutritionItemBreakdown) {
    val barColor = HealthColors.colorForNutrition(item.dimension)
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    modifier = Modifier
                        .width(3.5.dp)
                        .height(13.dp)
                        .clip(RoundedCornerShape(2.dp))
                        .background(barColor)
                )
                Spacer(Modifier.width(7.dp))
                Text(
                    text = item.dimension.label,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Medium,
                    color = HealthColors.TextPrimary
                )
                Spacer(Modifier.width(6.dp))
                when (item.status) {
                    NutritionStatus.LOW -> Icon(
                        imageVector = AppIcons.ArrowDownward,
                        contentDescription = "偏低",
                        tint = HealthColors.StatusRed,
                        modifier = Modifier.size(14.dp)
                    )
                    NutritionStatus.HIGH -> Icon(
                        imageVector = AppIcons.ArrowUpward,
                        contentDescription = "偏高",
                        tint = HealthColors.StatusOrange,
                        modifier = Modifier.size(14.dp)
                    )
                    NutritionStatus.OPTIMAL -> Icon(
                        imageVector = Icons.Rounded.CheckCircle,
                        contentDescription = "达标",
                        tint = HealthColors.PrimaryGreen,
                        modifier = Modifier.size(14.dp)
                    )
                }
            }
            Spacer(Modifier.height(4.dp))
            Row(verticalAlignment = Alignment.Bottom) {
                Text(
                    text = "${FormatUtils.fmt2(item.actualGrams)} 克",
                    fontSize = 18.sp,
                    fontWeight = FontWeight.Bold,
                    color = HealthColors.TextPrimary
                )
                Spacer(Modifier.width(8.dp))
                Text(
                    text = "参考: ${FormatUtils.fmt1(item.range.minG)}克 ~ ${FormatUtils.fmt1(item.range.maxG)}克",
                    fontSize = 12.sp,
                    color = HealthColors.TextMuted,
                    modifier = Modifier.padding(bottom = 2.dp)
                )
            }
        }

        Text(
            text = "${FormatUtils.fmt2(item.massPercent)}%",
            fontSize = 16.sp,
            fontWeight = FontWeight.SemiBold,
            color = Color(0xFF2B3830)
        )
    }
}
