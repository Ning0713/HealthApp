package com.ningfive.healthapp.ui.theme

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.ningfive.healthapp.domain.model.NutritionDimension
import java.util.Locale

object HealthColors {
    val HeaderMintGreen = Color(0xFF5EA870)
    val HeaderMintLight = Color(0xFF72BA83)
    val PrimaryGreen = Color(0xFF52B765)
    val PrimaryGreenDeep = Color(0xFF3E9C52)
    val PrimaryGreenSoft = Color(0xFF74C684)
    val SoftGreenBg = Color(0xFFEBF6ED)
    val SelectedDayCircle = Color(0xFFBFE6C7)
    val FastingSage = Color(0xFFB8D6BC)

    val PageBg = Color(0xFFF6FAF7)
    val CardSurface = Color(0xFFFFFFFF)
    val CardBorder = Color(0xFFE7EFE9)
    val SubtleDivider = Color(0xFFF0F4F1)
    val SegmentedBg = Color(0xFFEDF2EE)

    val TextPrimary = Color(0xFF1E2A22)
    val TextSecondary = Color(0xFF6B7B71)
    val TextMuted = Color(0xFF9AA89F)

    // Water & Exercise Blue
    val WaterBlue = Color(0xFF4E95D9)
    val WaterSoftBg = Color(0xFFEBF4FC)
    val ExerciseBlue = Color(0xFF5A9BFF)

    // 6-Dimension Nutrition Palette (aligned with Mi Fitness)
    val NutriFatYellow = Color(0xFFF5CC3D)
    val NutriCarbSky = Color(0xFF59BCEF)
    val NutriProteinIndigo = Color(0xFF5E86F3)
    val NutriFiberLime = Color(0xFFA6E042)
    val NutriMineralPurple = Color(0xFF8E7CF6)
    val NutriVitaminGreen = Color(0xFF57C76E)

    // Semantic Status & Heatmap
    val StatusGreen = Color(0xFF6EC87B)
    val StatusYellow = Color(0xFFF2D06B)
    val StatusOrange = Color(0xFFE88B28)
    val StatusRed = Color(0xFFE66767)
    val HeatmapEmpty = Color(0xFFEDF1EE)

    fun colorForNutrition(dim: NutritionDimension): Color = when (dim) {
        NutritionDimension.FAT -> NutriFatYellow
        NutritionDimension.CARBS -> NutriCarbSky
        NutritionDimension.PROTEIN -> NutriProteinIndigo
        NutritionDimension.FIBER -> NutriFiberLime
        NutritionDimension.MINERALS -> NutriMineralPurple
        NutritionDimension.VITAMINS -> NutriVitaminGreen
    }
}

private val LightColorScheme = lightColorScheme(
    primary = HealthColors.PrimaryGreen,
    onPrimary = Color.White,
    primaryContainer = HealthColors.SoftGreenBg,
    onPrimaryContainer = HealthColors.PrimaryGreenDeep,
    secondary = HealthColors.WaterBlue,
    onSecondary = Color.White,
    secondaryContainer = HealthColors.WaterSoftBg,
    onSecondaryContainer = HealthColors.WaterBlue,
    background = HealthColors.PageBg,
    onBackground = HealthColors.TextPrimary,
    surface = HealthColors.CardSurface,
    onSurface = HealthColors.TextPrimary,
    surfaceVariant = HealthColors.SegmentedBg,
    onSurfaceVariant = HealthColors.TextSecondary,
    outline = HealthColors.CardBorder,
    error = HealthColors.StatusRed
)

@Composable
fun HealthAppTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = LightColorScheme,
        content = content
    )
}

@Composable
fun HealthCard(
    modifier: Modifier = Modifier,
    containerColor: Color = HealthColors.CardSurface,
    borderColor: Color = HealthColors.CardBorder,
    cornerRadius: Dp = 20.dp,
    contentPadding: Dp = 16.dp,
    content: @Composable ColumnScope.() -> Unit
) {
    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(cornerRadius),
        color = containerColor,
        border = BorderStroke(1.dp, borderColor),
        shadowElevation = 0.5.dp
    ) {
        Column(modifier = Modifier.padding(contentPadding), content = content)
    }
}

object FormatUtils {
    fun fmt1(v: Float): String =
        if (v == v.toInt().toFloat()) v.toInt().toString()
        else String.format(Locale.US, "%.1f", v)

    fun fmt2(v: Float): String {
        val rounded = String.format(Locale.US, "%.2f", v)
        return rounded.trimEnd('0').trimEnd('.')
    }

    fun fmtKcal(v: Float): String = fmt1(v)

    fun fmtDistanceKm(meters: Float?): String? {
        if (meters == null || meters <= 0f) return null
        return String.format(Locale.US, "%.2f 公里", meters / 1000f)
    }
}
