package com.ningfive.healthapp.ui.components

import com.ningfive.healthapp.ui.theme.AppIcons
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.ningfive.healthapp.data.local.entity.FoodItemEntity
import com.ningfive.healthapp.data.local.entity.MealType
import com.ningfive.healthapp.domain.calculator.CalorieCalculator
import com.ningfive.healthapp.ui.theme.FormatUtils
import com.ningfive.healthapp.ui.theme.HealthColors
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import kotlin.math.max
import kotlin.math.roundToInt

/**
 * ShiKaKa-inspired Food Portion & 6-Dimension Macro Bottom Sheet:
 * - Date & Meal segmented capsules
 * - 5-dot calorie density meter + favorite toggle
 * - Unified 3-color macro proportion bar + micro-nutrients preview (fiber, minerals, vitamins)
 * - Live kcal / grams readout
 * - Tactile +/- stepper, dark value pill, ruler slider & multi-unit switcher
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun FoodPortionSheet(
    food: FoodItemEntity,
    initialDate: LocalDate,
    initialMealType: MealType,
    initialUnitName: String = food.defaultUnitName,
    initialAmount: Float = if (food.defaultUnitName == "克") 100f else 1f,
    confirmButtonText: String = "添加记录",
    onToggleFavorite: () -> Unit,
    onDismiss: () -> Unit,
    onConfirm: (date: LocalDate, mealType: MealType, unitName: String, amount: Float, grams: Float) -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val units = remember(food) { food.unitOptions() }

    var selectedDate by remember { mutableStateOf(initialDate) }
    var selectedMeal by remember { mutableStateOf(initialMealType) }
    var selectedUnit by remember {
        mutableStateOf(units.firstOrNull { it.name == initialUnitName } ?: units.last())
    }
    var amount by remember { mutableFloatStateOf(initialAmount) }
    var showManualInput by remember { mutableStateOf(false) }
    var manualText by remember { mutableStateOf(FormatUtils.fmt1(initialAmount)) }

    val isGramUnit = selectedUnit.name == "克"
    val step = if (isGramUnit) 10f else 0.5f
    val maxSlider = if (isGramUnit) 500f else 5f
    val grams = (amount * selectedUnit.grams).coerceAtLeast(1f)
    val nutrients = CalorieCalculator.calculateNutrientsForGrams(food, grams)
    val densityDots = CalorieCalculator.calorieDensityDots(food.kcalPer100g)

    val macroKcalSum = max(1f, nutrients.carbs * 4f + nutrients.protein * 4f + nutrients.fat * 9f)
    val carbPct = ((nutrients.carbs * 4f / macroKcalSum) * 100f).roundToInt()
    val proPct = ((nutrients.protein * 4f / macroKcalSum) * 100f).roundToInt()
    val fatPct = (100 - carbPct - proPct).coerceAtLeast(0)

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
            // Date & Close row
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                val today = LocalDate.now()
                val dateOptions = listOf(
                    today.minusDays(1) to "昨天",
                    today to "今天",
                    if (selectedDate != today && selectedDate != today.minusDays(1)) {
                        selectedDate to selectedDate.format(DateTimeFormatter.ofPattern("M月d日"))
                    } else {
                        today.plusDays(1) to "明天"
                    }
                )
                Surface(
                    shape = RoundedCornerShape(20.dp),
                    color = Color.White,
                    border = androidx.compose.foundation.BorderStroke(1.dp, HealthColors.CardBorder)
                ) {
                    Row(modifier = Modifier.padding(3.dp)) {
                        dateOptions.forEach { (d, label) ->
                            val active = d == selectedDate
                            Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(16.dp))
                                    .background(if (active) HealthColors.PrimaryGreen else Color.Transparent)
                                    .clickable { selectedDate = d }
                                    .padding(horizontal = 12.dp, vertical = 6.dp)
                            ) {
                                Text(
                                    text = label,
                                    fontSize = 13.sp,
                                    color = if (active) Color.White else HealthColors.TextSecondary,
                                    fontWeight = if (active) FontWeight.SemiBold else FontWeight.Normal
                                )
                            }
                        }
                    }
                }
                IconButton(onClick = onDismiss) {
                    Icon(Icons.Rounded.Close, contentDescription = "关闭", tint = HealthColors.TextSecondary)
                }
            }

            // Meal selector capsule
            Surface(
                shape = RoundedCornerShape(20.dp),
                color = Color.White,
                border = androidx.compose.foundation.BorderStroke(1.dp, HealthColors.CardBorder)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(3.dp),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    MealType.entries.forEach { meal ->
                        val active = meal == selectedMeal
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .clip(RoundedCornerShape(16.dp))
                                .background(if (active) HealthColors.PrimaryGreen else Color.Transparent)
                                .clickable { selectedMeal = meal }
                                .padding(vertical = 7.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = meal.label,
                                fontSize = 13.sp,
                                color = if (active) Color.White else HealthColors.TextSecondary,
                                fontWeight = if (active) FontWeight.SemiBold else FontWeight.Normal
                            )
                        }
                    }
                }
            }

            // Food hero card with 5-dot density meter & unified 3-color macro bar
            Surface(
                shape = RoundedCornerShape(20.dp),
                color = Color.White,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = food.name,
                                fontSize = 18.sp,
                                fontWeight = FontWeight.Bold,
                                color = HealthColors.TextPrimary
                            )
                            Spacer(Modifier.height(6.dp))
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Text("热量密度", fontSize = 11.sp, color = HealthColors.TextMuted)
                                repeat(5) { idx ->
                                    Box(
                                        modifier = Modifier
                                            .width(6.dp)
                                            .height(12.dp)
                                            .clip(RoundedCornerShape(3.dp))
                                            .background(
                                                if (idx < densityDots) {
                                                    if (densityDots >= 4) HealthColors.StatusOrange else HealthColors.StatusYellow
                                                } else {
                                                    HealthColors.SegmentedBg
                                                }
                                            )
                                    )
                                }
                                Spacer(Modifier.width(6.dp))
                                Text(
                                    text = "${FormatUtils.fmt1(food.kcalPer100g)}千卡/100克",
                                    fontSize = 11.sp,
                                    color = HealthColors.TextMuted
                                )
                            }
                        }
                        FavoriteStarButton(
                            isFavorite = food.isFavorite,
                            showLabel = true,
                            onClick = onToggleFavorite
                        )
                    }

                    Spacer(Modifier.height(12.dp))

                    // Unified 3-color macro bar
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(7.dp)
                            .clip(RoundedCornerShape(4.dp))
                    ) {
                        if (carbPct > 0) Box(
                            Modifier
                                .weight(carbPct.toFloat())
                                .height(7.dp)
                                .background(HealthColors.NutriCarbSky)
                        )
                        if (proPct > 0) Box(
                            Modifier
                                .weight(proPct.toFloat())
                                .height(7.dp)
                                .background(HealthColors.NutriProteinIndigo)
                        )
                        if (fatPct > 0) Box(
                            Modifier
                                .weight(fatPct.toFloat())
                                .height(7.dp)
                                .background(HealthColors.NutriFatYellow)
                        )
                    }

                    Spacer(Modifier.height(8.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            "碳水 ${FormatUtils.fmt1(nutrients.carbs)}g ($carbPct%)",
                            fontSize = 12.sp,
                            color = HealthColors.NutriCarbSky,
                            fontWeight = FontWeight.Medium
                        )
                        Text(
                            "蛋白 ${FormatUtils.fmt1(nutrients.protein)}g ($proPct%)",
                            fontSize = 12.sp,
                            color = HealthColors.NutriProteinIndigo,
                            fontWeight = FontWeight.Medium
                        )
                        Text(
                            "脂肪 ${FormatUtils.fmt1(nutrients.fat)}g ($fatPct%)",
                            fontSize = 12.sp,
                            color = HealthColors.StatusOrange,
                            fontWeight = FontWeight.Medium
                        )
                    }

                    Spacer(Modifier.height(6.dp))
                    // Micro-nutrients row (matching 6-dim nutrition model)
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            "膳食纤维 ${FormatUtils.fmt2(nutrients.fiber)}g",
                            fontSize = 11.sp,
                            color = HealthColors.TextSecondary
                        )
                        Text(
                            "矿物质 ${FormatUtils.fmt2(nutrients.minerals)}g",
                            fontSize = 11.sp,
                            color = HealthColors.TextSecondary
                        )
                        Text(
                            "维生素 ${FormatUtils.fmt2(nutrients.vitamins)}g",
                            fontSize = 11.sp,
                            color = HealthColors.TextSecondary
                        )
                    }
                }
            }

            // Live calculation readout
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(verticalAlignment = Alignment.Bottom) {
                    Text(
                        text = "${FormatUtils.fmt1(nutrients.calories)} 千卡",
                        fontSize = 20.sp,
                        fontWeight = FontWeight.Bold,
                        color = HealthColors.PrimaryGreen
                    )
                    Text(
                        text = " / ${FormatUtils.fmt1(grams)}克",
                        fontSize = 15.sp,
                        color = HealthColors.TextPrimary,
                        modifier = Modifier.padding(bottom = 1.dp)
                    )
                }
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = HealthColors.SegmentedBg,
                    modifier = Modifier
                        .clip(RoundedCornerShape(14.dp))
                        .clickable {
                            manualText = FormatUtils.fmt1(amount)
                            showManualInput = !showManualInput
                        }
                ) {
                    Text(
                        text = if (showManualInput) "收起键盘" else "手动输数值",
                        fontSize = 12.sp,
                        color = HealthColors.TextSecondary,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                    )
                }
            }

            if (showManualInput) {
                OutlinedTextField(
                    value = manualText,
                    onValueChange = { raw ->
                        manualText = raw
                        raw.toFloatOrNull()?.takeIf { it > 0f }?.let { amount = it }
                    },
                    label = { Text("输入数量 (${selectedUnit.name})") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    modifier = Modifier.fillMaxWidth()
                )
            }

            // Tactile stepper + dark center capsule + slider
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.Center,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Surface(
                    shape = CircleShape,
                    color = HealthColors.SoftGreenBg,
                    modifier = Modifier
                        .size(40.dp)
                        .clip(CircleShape)
                        .clickable {
                            val next = (amount - step).coerceAtLeast(if (isGramUnit) 5f else 0.25f)
                            amount = (next * 10f).roundToInt() / 10f
                        }
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(AppIcons.Remove, contentDescription = "减少", tint = HealthColors.TextPrimary)
                    }
                }
                Spacer(Modifier.width(16.dp))
                Surface(
                    shape = RoundedCornerShape(20.dp),
                    color = Color(0xFF333A42)
                ) {
                    Text(
                        text = FormatUtils.fmt1(amount),
                        color = Color.White,
                        fontSize = 20.sp,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.padding(horizontal = 26.dp, vertical = 8.dp)
                    )
                }
                Spacer(Modifier.width(16.dp))
                Surface(
                    shape = CircleShape,
                    color = HealthColors.SoftGreenBg,
                    modifier = Modifier
                        .size(40.dp)
                        .clip(CircleShape)
                        .clickable {
                            val next = amount + step
                            amount = (next * 10f).roundToInt() / 10f
                        }
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(Icons.Rounded.Add, contentDescription = "增加", tint = HealthColors.TextPrimary)
                    }
                }
            }

            Slider(
                value = amount.coerceIn(0f, maxSlider),
                onValueChange = { v ->
                    amount = if (isGramUnit) {
                        ((v / 5f).roundToInt() * 5f).coerceAtLeast(5f)
                    } else {
                        ((v * 10f).roundToInt() / 10f).coerceAtLeast(0.1f)
                    }
                },
                valueRange = (if (isGramUnit) 5f else 0.1f)..maxSlider,
                colors = SliderDefaults.colors(
                    thumbColor = HealthColors.PrimaryGreen,
                    activeTrackColor = HealthColors.PrimaryGreen,
                    inactiveTrackColor = HealthColors.SegmentedBg
                )
            )

            // Unit switcher row
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.Center,
                verticalAlignment = Alignment.CenterVertically
            ) {
                units.forEach { u ->
                    val active = u.name == selectedUnit.name
                    Text(
                        text = u.name,
                        fontSize = 15.sp,
                        fontWeight = if (active) FontWeight.Bold else FontWeight.Normal,
                        color = if (active) HealthColors.PrimaryGreen else HealthColors.TextSecondary,
                        modifier = Modifier
                            .clip(RoundedCornerShape(10.dp))
                            .clickable {
                                if (u.name != selectedUnit.name) {
                                    selectedUnit = u
                                    amount = if (u.name == "克") 100f else 1f
                                    manualText = FormatUtils.fmt1(amount)
                                }
                            }
                            .padding(horizontal = 14.dp, vertical = 6.dp)
                    )
                }
            }

            // Confirm CTA button
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(52.dp)
                    .clip(RoundedCornerShape(26.dp))
                    .background(
                        Brush.horizontalGradient(
                            listOf(HealthColors.PrimaryGreen, HealthColors.PrimaryGreenSoft)
                        )
                    )
                    .clickable {
                        onConfirm(selectedDate, selectedMeal, selectedUnit.name, amount, grams)
                    },
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = confirmButtonText,
                    color = Color.White,
                    fontSize = 16.sp,
                    fontWeight = FontWeight.Bold
                )
            }
            Spacer(Modifier.height(6.dp))
        }
    }
}

@Composable
fun FavoriteStarButton(
    isFavorite: Boolean,
    showLabel: Boolean = false,
    onClick: () -> Unit
) {
    val starScale by animateFloatAsState(
        targetValue = if (isFavorite) 1.15f else 1.0f,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioMediumBouncy,
            stiffness = Spring.StiffnessMedium
        ),
        label = "favorite_star_scale"
    )
    val starGold = Color(0xFFFFA000)
    val activeBg = Color(0xFFFFF4CC)

    Surface(
        shape = RoundedCornerShape(18.dp),
        color = if (isFavorite) activeBg else Color.Transparent,
        modifier = Modifier
            .clip(RoundedCornerShape(18.dp))
            .clickable { onClick() }
    ) {
        Row(
            modifier = Modifier.padding(
                horizontal = if (showLabel) 10.dp else 7.dp,
                vertical = 6.dp
            ),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                imageVector = if (isFavorite) Icons.Rounded.Star else AppIcons.StarBorder,
                contentDescription = if (isFavorite) "已收藏" else "收藏",
                tint = if (isFavorite) starGold else HealthColors.TextMuted,
                modifier = Modifier
                    .size(22.dp)
                    .scale(starScale)
            )
            if (showLabel) {
                Spacer(Modifier.width(4.dp))
                Text(
                    text = if (isFavorite) "已收藏" else "收藏",
                    fontSize = 12.sp,
                    fontWeight = if (isFavorite) FontWeight.Bold else FontWeight.Medium,
                    color = if (isFavorite) starGold else HealthColors.TextSecondary
                )
            }
        }
    }
}
