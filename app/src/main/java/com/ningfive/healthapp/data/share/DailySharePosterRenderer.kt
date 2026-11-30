package com.ningfive.healthapp.data.share

import android.content.ClipData
import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.Typeface
import android.net.Uri
import android.os.Environment
import android.provider.MediaStore
import androidx.core.content.FileProvider
import com.ningfive.healthapp.data.local.entity.ExerciseLogEntity
import com.ningfive.healthapp.data.local.entity.FoodLogEntity
import com.ningfive.healthapp.data.local.entity.MealType
import com.ningfive.healthapp.domain.model.NutritionDimension
import com.ningfive.healthapp.domain.model.NutritionItemBreakdown
import com.ningfive.healthapp.domain.model.NutritionStatus
import com.ningfive.healthapp.ui.theme.FormatUtils
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import kotlin.math.abs
import kotlin.math.roundToInt

data class DailyShareSnapshot(
    val date: LocalDate,
    val nickname: String,
    val dailyBudgetKcal: Int,
    val intakeKcal: Float,
    val burnedKcal: Float,
    val remainingKcal: Float,
    val netKcal: Float,
    val waterTotalMl: Int,
    val waterGoalMl: Int,
    val activeFastingPlan: String?,
    val breakdown: List<NutritionItemBreakdown>,
    val foodLogs: List<FoodLogEntity>,
    val exerciseLogs: List<ExerciseLogEntity>
)

object DailySharePosterRenderer {

    private const val POSTER_WIDTH = 1080
    private const val MARGIN_X = 48f
    private const val MAX_MEAL_ROWS = 12
    private const val MAX_EXERCISE_ROWS = 4
    private const val SHARED_POSTER_DIR = "shared_posters"

    private val weekNames = listOf("周一", "周二", "周三", "周四", "周五", "周六", "周日")

    fun formatDateBadge(date: LocalDate): String {
        val datePart = date.format(DateTimeFormatter.ofPattern("yyyy年M月d日"))
        val weekPart = weekNames[(date.dayOfWeek.value - 1).coerceIn(0, 6)]
        return "$datePart · $weekPart"
    }

    internal fun computePosterHeight(snapshot: DailyShareSnapshot): Int {
        val grouped = snapshot.foodLogs.groupBy { MealType.fromName(it.mealType) }
        val activeMeals = MealType.entries.filter { !grouped[it].isNullOrEmpty() }
        val displayedItems = snapshot.foodLogs.size.coerceAtMost(MAX_MEAL_ROWS)
        val hasOverflow = snapshot.foodLogs.size > MAX_MEAL_ROWS

        val headerAndHeroEnd = 570f
        val nutritionCardH = 380f
        val dualStripH = 160f

        val mealsCardH = if (activeMeals.isEmpty()) {
            190f
        } else {
            val mealHeadersH = activeMeals.size * 68f
            val rowsH = displayedItems * 76f
            val overflowH = if (hasOverflow) 54f else 0f
            106f + mealHeadersH + rowsH + overflowH
        }

        val exerciseCardH = if (snapshot.exerciseLogs.isEmpty()) {
            0f
        } else {
            val exRows = snapshot.exerciseLogs.size.coerceAtMost(MAX_EXERCISE_ROWS)
            110f + exRows * 72f + 24f
        }

        val footerH = 110f
        val gaps = if (exerciseCardH > 0f) 24f * 4 else 24f * 3
        return (headerAndHeroEnd + gaps + nutritionCardH + dualStripH + mealsCardH + exerciseCardH + footerH)
            .roundToInt()
            .coerceAtLeast(1380)
    }

    fun renderPosterBitmap(snapshot: DailyShareSnapshot): Bitmap {
        val width = POSTER_WIDTH
        val height = computePosterHeight(snapshot)
        val bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)

        // Page background
        canvas.drawColor(Color.parseColor("#F4F9F5"))

        val contentW = width - MARGIN_X * 2f

        // 1. Mint-green gradient header banner
        val headerHeight = 360f
        val headerPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = LinearGradient(
                0f, 0f, 0f, headerHeight,
                Color.parseColor("#5EA870"),
                Color.parseColor("#47915A"),
                Shader.TileMode.CLAMP
            )
        }
        canvas.drawRect(0f, 0f, width.toFloat(), headerHeight, headerPaint)

        // Subtle decorative rings
        val ringPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = 6f
            color = Color.argb(24, 255, 255, 255)
        }
        canvas.drawCircle(160f, 110f, 140f, ringPaint)
        canvas.drawCircle(940f, 80f, 110f, ringPaint)
        canvas.drawCircle(600f, 340f, 160f, ringPaint)

        // Brand title & subtitle
        val brandPaint = textPaint(44f, Color.WHITE, bold = true)
        canvas.drawText("轻卡健康 · 每日打卡", MARGIN_X, 118f, brandPaint)

        val nickPaint = textPaint(26f, Color.argb(225, 255, 255, 255))
        canvas.drawText("${snapshot.nickname} 的健康记录", MARGIN_X, 166f, nickPaint)

        // Date pill on top right
        val dateText = formatDateBadge(snapshot.date)
        val dateTextPaint = textPaint(24f, Color.WHITE, bold = true)
        val dateW = dateTextPaint.measureText(dateText) + 44f
        val datePill = RectF(width - MARGIN_X - dateW, 82f, width - MARGIN_X, 134f)
        val pillBg = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.argb(56, 255, 255, 255) }
        canvas.drawRoundRect(datePill, 26f, 26f, pillBg)
        canvas.drawText(dateText, datePill.left + 22f, datePill.top + 35f, dateTextPaint)

        // 2. Hero Calorie Summary Card (overlapping header)
        var y = 216f
        val heroH = 340f
        drawCard(canvas, RectF(MARGIN_X, y, width - MARGIN_X, y + heroH))

        val isOver = snapshot.remainingKcal < 0f
        val thirdLabel = if (isOver) "已超标" else "还可以吃"
        val thirdColor = if (isOver) Color.parseColor("#E66767") else Color.parseColor("#3E9C52")

        val colW = contentW / 3f
        drawHeroMetric(
            canvas = canvas,
            centerX = MARGIN_X + colW * 0.5f,
            topY = y + 48f,
            label = "今日摄入",
            value = snapshot.intakeKcal.roundToInt().toString(),
            unit = "千卡",
            valueColor = Color.parseColor("#1E2A22")
        )
        drawHeroMetric(
            canvas = canvas,
            centerX = MARGIN_X + colW * 1.5f,
            topY = y + 48f,
            label = "运动消耗",
            value = snapshot.burnedKcal.roundToInt().toString(),
            unit = "千卡",
            valueColor = Color.parseColor("#4E95D9")
        )
        drawHeroMetric(
            canvas = canvas,
            centerX = MARGIN_X + colW * 2.5f,
            topY = y + 48f,
            label = thirdLabel,
            value = abs(snapshot.remainingKcal).roundToInt().toString(),
            unit = "千卡",
            valueColor = thirdColor
        )

        // Vertical dividers between the 3 hero columns
        val divPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#EEF3EF")
            strokeWidth = 2f
        }
        canvas.drawLine(MARGIN_X + colW, y + 54f, MARGIN_X + colW, y + 190f, divPaint)
        canvas.drawLine(MARGIN_X + colW * 2f, y + 54f, MARGIN_X + colW * 2f, y + 190f, divPaint)

        // Calorie progress bar inside Hero Card
        val effectiveBudget = (snapshot.dailyBudgetKcal + snapshot.burnedKcal).coerceAtLeast(1f)
        val calProgress = (snapshot.intakeKcal / effectiveBudget).coerceIn(0f, 1f)
        val barRect = RectF(MARGIN_X + 36f, y + 232f, width - MARGIN_X - 36f, y + 252f)
        drawProgressBar(
            canvas = canvas,
            rect = barRect,
            progress = calProgress,
            fillColor = if (isOver) Color.parseColor("#E66767") else Color.parseColor("#52B765"),
            trackColor = Color.parseColor("#EAF2EC")
        )

        val budgetNote = "每日目标 ${snapshot.dailyBudgetKcal} 千卡  ·  净热量 ${snapshot.netKcal.roundToInt()} 千卡"
        canvas.drawText(budgetNote, MARGIN_X + 36f, y + 298f, textPaint(24f, Color.parseColor("#6B7B71")))

        y += heroH + 24f

        // 3. 6-Dimension Nutrition Structure Card
        val nutCardH = 380f
        drawCard(canvas, RectF(MARGIN_X, y, width - MARGIN_X, y + nutCardH))
        canvas.drawText("6 维营养结构", MARGIN_X + 34f, y + 56f, textPaint(30f, Color.parseColor("#1E2A22"), bold = true))

        val donutCenterX = MARGIN_X + 168f
        val donutCenterY = y + 220f
        val donutRadius = 104f
        drawNutritionDonut(
            canvas = canvas,
            cx = donutCenterX,
            cy = donutCenterY,
            radius = donutRadius,
            intakeKcal = snapshot.intakeKcal,
            breakdown = snapshot.breakdown
        )

        // 2x3 grid of 6 dimensions on the right
        val gridLeft = MARGIN_X + 324f
        val gridColW = (width - MARGIN_X - 34f - gridLeft) / 2f
        val orderedDims = listOf(
            NutritionDimension.CARBS,
            NutritionDimension.PROTEIN,
            NutritionDimension.FAT,
            NutritionDimension.FIBER,
            NutritionDimension.MINERALS,
            NutritionDimension.VITAMINS
        )
        val breakdownMap = snapshot.breakdown.associateBy { it.dimension }
        orderedDims.forEachIndexed { idx, dim ->
            val col = idx % 2
            val row = idx / 2
            val cellX = gridLeft + col * gridColW
            val cellY = y + 92f + row * 90f
            val item = breakdownMap[dim]
            drawNutritionCell(canvas, cellX, cellY, gridColW - 14f, dim, item)
        }

        y += nutCardH + 24f

        // 4. Dual Strip: Water + Exercise/Fasting
        val stripH = 160f
        val halfGap = 18f
        val halfW = (contentW - halfGap) / 2f

        // Left: Water
        val waterRect = RectF(MARGIN_X, y, MARGIN_X + halfW, y + stripH)
        drawCard(canvas, waterRect)
        canvas.drawText("喝水打卡", waterRect.left + 30f, waterRect.top + 48f, textPaint(26f, Color.parseColor("#4E95D9"), bold = true))
        canvas.drawText(
            "${snapshot.waterTotalMl} / ${snapshot.waterGoalMl} ml",
            waterRect.left + 30f,
            waterRect.top + 96f,
            textPaint(30f, Color.parseColor("#1E2A22"), bold = true)
        )
        val waterProg = if (snapshot.waterGoalMl > 0) (snapshot.waterTotalMl.toFloat() / snapshot.waterGoalMl).coerceIn(0f, 1f) else 0f
        drawProgressBar(
            canvas = canvas,
            rect = RectF(waterRect.left + 30f, waterRect.top + 118f, waterRect.right - 30f, waterRect.top + 132f),
            progress = waterProg,
            fillColor = Color.parseColor("#4E95D9"),
            trackColor = Color.parseColor("#EBF4FC")
        )

        // Right: Fasting or Exercise summary
        val rightRect = RectF(MARGIN_X + halfW + halfGap, y, width - MARGIN_X, y + stripH)
        drawCard(canvas, rightRect)
        if (!snapshot.activeFastingPlan.isNullOrBlank()) {
            canvas.drawText("轻断食状态", rightRect.left + 30f, rightRect.top + 48f, textPaint(26f, Color.parseColor("#3E9C52"), bold = true))
            canvas.drawText(
                "${snapshot.activeFastingPlan} 进行中",
                rightRect.left + 30f,
                rightRect.top + 96f,
                textPaint(30f, Color.parseColor("#1E2A22"), bold = true)
            )
            canvas.drawText("稳步坚持，保持健康节奏", rightRect.left + 30f, rightRect.top + 132f, textPaint(22f, Color.parseColor("#6B7B71")))
        } else {
            canvas.drawText("运动汇总", rightRect.left + 30f, rightRect.top + 48f, textPaint(26f, Color.parseColor("#3E9C52"), bold = true))
            val exTitle = if (snapshot.exerciseLogs.isEmpty()) "今日休息日" else "${snapshot.exerciseLogs.size} 项 · ${snapshot.burnedKcal.roundToInt()} 千卡"
            canvas.drawText(exTitle, rightRect.left + 30f, rightRect.top + 96f, textPaint(30f, Color.parseColor("#1E2A22"), bold = true))
            val exSub = if (snapshot.exerciseLogs.isEmpty()) "适当散步也有益代谢" else "总时长 ${snapshot.exerciseLogs.sumOf { it.durationMinutes }} 分钟"
            canvas.drawText(exSub, rightRect.left + 30f, rightRect.top + 132f, textPaint(22f, Color.parseColor("#6B7B71")))
        }

        y += stripH + 24f

        // 5. Meal Details Card
        val grouped = snapshot.foodLogs.groupBy { MealType.fromName(it.mealType) }
        val activeMeals = MealType.entries.filter { !grouped[it].isNullOrEmpty() }
        val displayedItemsCount = snapshot.foodLogs.size.coerceAtMost(MAX_MEAL_ROWS)
        val hasOverflow = snapshot.foodLogs.size > MAX_MEAL_ROWS
        val mealsCardH = if (activeMeals.isEmpty()) {
            190f
        } else {
            106f + activeMeals.size * 68f + displayedItemsCount * 76f + (if (hasOverflow) 54f else 0f)
        }
        drawCard(canvas, RectF(MARGIN_X, y, width - MARGIN_X, y + mealsCardH))
        canvas.drawText("今日饮食明细", MARGIN_X + 34f, y + 56f, textPaint(30f, Color.parseColor("#1E2A22"), bold = true))

        var curY = y + 84f
        if (activeMeals.isEmpty()) {
            canvas.drawText("今日尚未记录饮食，拍张照或搜索 1,000+ 食物库即可开始打卡", MARGIN_X + 34f, curY + 48f, textPaint(25f, Color.parseColor("#9AA89F")))
        } else {
            var remainingSlots = MAX_MEAL_ROWS
            for (meal in activeMeals) {
                if (remainingSlots <= 0) break
                val logs = grouped[meal].orEmpty()
                val mealKcal = logs.sumOf { it.calories.toDouble() }.toFloat()

                // Soft mint meal header bar
                val mealHeaderRect = RectF(MARGIN_X + 28f, curY, width - MARGIN_X - 28f, curY + 52f)
                val mealBgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.parseColor("#EBF6ED") }
                canvas.drawRoundRect(mealHeaderRect, 14f, 14f, mealBgPaint)
                canvas.drawText(meal.label, mealHeaderRect.left + 20f, mealHeaderRect.top + 35f, textPaint(25f, Color.parseColor("#3E9C52"), bold = true))
                val mealKcalStr = "${FormatUtils.fmt1(mealKcal)} 千卡"
                val mealKcalPaint = textPaint(24f, Color.parseColor("#52B765"), bold = true)
                canvas.drawText(mealKcalStr, mealHeaderRect.right - 20f - mealKcalPaint.measureText(mealKcalStr), mealHeaderRect.top + 35f, mealKcalPaint)
                curY += 68f

                for (log in logs) {
                    if (remainingSlots <= 0) break
                    remainingSlots--
                    val namePaint = textPaint(26f, Color.parseColor("#1E2A22"), bold = true)
                    val trimmedName = ellipsizeText(log.foodName, namePaint, contentW - 260f)
                    canvas.drawText(trimmedName, MARGIN_X + 36f, curY + 26f, namePaint)

                    val portionDesc = if (log.unitName == "克") {
                        "${FormatUtils.fmt1(log.grams)}g"
                    } else {
                        "${FormatUtils.fmt1(log.amount)}${log.unitName} (${FormatUtils.fmt1(log.grams)}g)"
                    }
                    canvas.drawText(portionDesc, MARGIN_X + 36f, curY + 56f, textPaint(21f, Color.parseColor("#8A998F")))

                    val kcalTxt = "${FormatUtils.fmt1(log.calories)} 千卡"
                    val kcalP = textPaint(26f, Color.parseColor("#3E9C52"), bold = true)
                    canvas.drawText(kcalTxt, width - MARGIN_X - 36f - kcalP.measureText(kcalTxt), curY + 38f, kcalP)
                    curY += 76f
                }
            }
            if (hasOverflow) {
                val extra = snapshot.foodLogs.size - MAX_MEAL_ROWS
                canvas.drawText("… 以及其余 $extra 项已记录食物", MARGIN_X + 36f, curY + 26f, textPaint(22f, Color.parseColor("#9AA89F")))
            }
        }

        y += mealsCardH + 24f

        // 6. Optional Exercise Details Card
        if (snapshot.exerciseLogs.isNotEmpty()) {
            val shownEx = snapshot.exerciseLogs.take(MAX_EXERCISE_ROWS)
            val exCardH = 110f + shownEx.size * 72f + 24f
            drawCard(canvas, RectF(MARGIN_X, y, width - MARGIN_X, y + exCardH))
            canvas.drawText("今日运动记录", MARGIN_X + 34f, y + 56f, textPaint(30f, Color.parseColor("#4E95D9"), bold = true))
            var exY = y + 92f
            for (ex in shownEx) {
                canvas.drawText(ex.exerciseName, MARGIN_X + 36f, exY + 26f, textPaint(26f, Color.parseColor("#1E2A22"), bold = true))
                val sub = buildList {
                    add("${ex.durationMinutes} 分钟")
                    FormatUtils.fmtDistanceKm(ex.distanceMeters)?.let { add(it) }
                }.joinToString(" · ")
                canvas.drawText(sub, MARGIN_X + 36f, exY + 54f, textPaint(21f, Color.parseColor("#8A998F")))
                val burnStr = "-${FormatUtils.fmt1(ex.caloriesBurned)} 千卡"
                val burnP = textPaint(26f, Color.parseColor("#4E95D9"), bold = true)
                canvas.drawText(burnStr, width - MARGIN_X - 36f - burnP.measureText(burnStr), exY + 38f, burnP)
                exY += 72f
            }
            y += exCardH + 24f
        }

        // 7. Footer Watermark
        val footerText = "轻卡健康 · 科学记录每一餐  |  ${snapshot.date}"
        val footerPaint = textPaint(23f, Color.parseColor("#93A499"))
        val fw = footerPaint.measureText(footerText)
        canvas.drawText(footerText, (width - fw) / 2f, height - 46f, footerPaint)

        return bitmap
    }

    suspend fun savePosterToGallery(
        context: Context,
        bitmap: Bitmap,
        date: LocalDate
    ): Result<Uri> = withContext(Dispatchers.IO) {
        runCatching {
            val fileName = "LightCal_${date}_${System.currentTimeMillis() % 10000}.png"
            val values = ContentValues().apply {
                put(MediaStore.Images.Media.DISPLAY_NAME, fileName)
                put(MediaStore.Images.Media.MIME_TYPE, "image/png")
                put(MediaStore.Images.Media.RELATIVE_PATH, "${Environment.DIRECTORY_PICTURES}/轻卡健康")
                put(MediaStore.Images.Media.IS_PENDING, 1)
            }
            val resolver = context.contentResolver
            val uri = resolver.insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, values)
                ?: throw IllegalStateException("系统相册创建图片记录失败")
            try {
                resolver.openOutputStream(uri)?.use { out ->
                    if (!bitmap.compress(Bitmap.CompressFormat.PNG, 100, out)) {
                        throw IllegalStateException("PNG 图片写入失败")
                    }
                    out.flush()
                } ?: throw IllegalStateException("无法打开相册输出流")

                val doneValues = ContentValues().apply {
                    put(MediaStore.Images.Media.IS_PENDING, 0)
                }
                resolver.update(uri, doneValues, null, null)
                uri
            } catch (e: Throwable) {
                runCatching { resolver.delete(uri, null, null) }
                throw e
            }
        }
    }

    suspend fun buildSharePosterIntent(
        context: Context,
        bitmap: Bitmap,
        date: LocalDate
    ): Result<Intent> = withContext(Dispatchers.IO) {
        runCatching {
            val dir = File(context.cacheDir, SHARED_POSTER_DIR).apply { mkdirs() }
            dir.listFiles()?.forEach { old -> runCatching { old.delete() } }
            val file = File(dir, "LightCal_${date}.png")
            FileOutputStream(file).use { out ->
                if (!bitmap.compress(Bitmap.CompressFormat.PNG, 100, out)) {
                    throw IllegalStateException("海报图片导出失败")
                }
                out.flush()
            }
            val uri = FileProvider.getUriForFile(
                context,
                "${context.packageName}.fileprovider",
                file
            )
            val shareIntent = Intent(Intent.ACTION_SEND).apply {
                type = "image/png"
                putExtra(Intent.EXTRA_STREAM, uri)
                putExtra(Intent.EXTRA_TEXT, "我的轻卡健康每日打卡（${formatDateBadge(date)}）")
                clipData = ClipData.newUri(context.contentResolver, "轻卡健康打卡卡片", uri)
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
            Intent.createChooser(shareIntent, "分享今日健康卡片").apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
        }
    }

    private fun drawCard(canvas: Canvas, rect: RectF) {
        val shadowPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE
            setShadowLayer(16f, 0f, 6f, Color.argb(18, 30, 60, 40))
        }
        canvas.drawRoundRect(rect, 32f, 32f, shadowPaint)
        val borderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = 2f
            color = Color.parseColor("#E7EFE9")
        }
        canvas.drawRoundRect(rect, 32f, 32f, borderPaint)
    }

    private fun drawHeroMetric(
        canvas: Canvas,
        centerX: Float,
        topY: Float,
        label: String,
        value: String,
        unit: String,
        valueColor: Int
    ) {
        val labelPaint = textPaint(24f, Color.parseColor("#6B7B71"))
        val valuePaint = textPaint(54f, valueColor, bold = true)
        val unitPaint = textPaint(20f, Color.parseColor("#9AA89F"))

        canvas.drawText(label, centerX - labelPaint.measureText(label) / 2f, topY + 22f, labelPaint)
        canvas.drawText(value, centerX - valuePaint.measureText(value) / 2f, topY + 94f, valuePaint)
        canvas.drawText(unit, centerX - unitPaint.measureText(unit) / 2f, topY + 130f, unitPaint)
    }

    private fun drawProgressBar(
        canvas: Canvas,
        rect: RectF,
        progress: Float,
        fillColor: Int,
        trackColor: Int
    ) {
        val radius = rect.height() / 2f
        val trackPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = trackColor }
        canvas.drawRoundRect(rect, radius, radius, trackPaint)
        if (progress > 0f) {
            val fillRight = (rect.left + rect.width() * progress).coerceAtLeast(rect.left + rect.height())
            val fillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = fillColor }
            canvas.drawRoundRect(RectF(rect.left, rect.top, fillRight, rect.bottom), radius, radius, fillPaint)
        }
    }

    private fun drawNutritionDonut(
        canvas: Canvas,
        cx: Float,
        cy: Float,
        radius: Float,
        intakeKcal: Float,
        breakdown: List<NutritionItemBreakdown>
    ) {
        val ringRect = RectF(cx - radius, cy - radius, cx + radius, cy + radius)
        val strokePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = 28f
            strokeCap = Paint.Cap.BUTT
        }
        val totalGrams = breakdown.sumOf { it.actualGrams.toDouble() }.toFloat()
        if (totalGrams <= 0.01f) {
            strokePaint.color = Color.parseColor("#EAF0EC")
            canvas.drawArc(ringRect, 0f, 360f, false, strokePaint)
        } else {
            var startAngle = -90f
            for (item in breakdown) {
                if (item.actualGrams <= 0f) continue
                val sweep = (item.actualGrams / totalGrams) * 360f
                strokePaint.color = colorIntForDimension(item.dimension)
                canvas.drawArc(ringRect, startAngle, sweep.coerceAtLeast(2f), false, strokePaint)
                startAngle += sweep
            }
        }

        val kcalText = intakeKcal.roundToInt().toString()
        val valP = textPaint(40f, Color.parseColor("#1E2A22"), bold = true)
        val unitP = textPaint(20f, Color.parseColor("#7D8E83"))
        canvas.drawText(kcalText, cx - valP.measureText(kcalText) / 2f, cy + 8f, valP)
        canvas.drawText("千卡", cx - unitP.measureText("千卡") / 2f, cy + 38f, unitP)
    }

    private fun drawNutritionCell(
        canvas: Canvas,
        left: Float,
        top: Float,
        cellW: Float,
        dim: NutritionDimension,
        item: NutritionItemBreakdown?
    ) {
        val barPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = colorIntForDimension(dim) }
        canvas.drawRoundRect(RectF(left, top + 6f, left + 8f, top + 58f), 4f, 4f, barPaint)

        canvas.drawText(dim.shortLabel, left + 18f, top + 28f, textPaint(23f, Color.parseColor("#6B7B71")))
        val actual = item?.actualGrams ?: 0f
        val gramsStr = "${FormatUtils.fmt1(actual)}g"
        canvas.drawText(gramsStr, left + 18f, top + 60f, textPaint(26f, Color.parseColor("#1E2A22"), bold = true))

        if (item != null && actual > 0f) {
            val statusColor = when (item.status) {
                NutritionStatus.OPTIMAL -> Color.parseColor("#3E9C52")
                NutritionStatus.LOW -> Color.parseColor("#E88B28")
                NutritionStatus.HIGH -> Color.parseColor("#E66767")
            }
            val stP = textPaint(20f, statusColor, bold = true)
            val stText = item.status.label
            canvas.drawText(stText, left + cellW - stP.measureText(stText), top + 28f, stP)
        }
    }

    private fun colorIntForDimension(dim: NutritionDimension): Int = when (dim) {
        NutritionDimension.FAT -> Color.parseColor("#F5CC3D")
        NutritionDimension.CARBS -> Color.parseColor("#59BCEF")
        NutritionDimension.PROTEIN -> Color.parseColor("#5E86F3")
        NutritionDimension.FIBER -> Color.parseColor("#A6E042")
        NutritionDimension.MINERALS -> Color.parseColor("#8E7CF6")
        NutritionDimension.VITAMINS -> Color.parseColor("#57C76E")
    }

    private fun textPaint(sizePx: Float, color: Int, bold: Boolean = false): Paint =
        Paint(Paint.ANTI_ALIAS_FLAG).apply {
            textSize = sizePx
            this.color = color
            typeface = if (bold) Typeface.DEFAULT_BOLD else Typeface.DEFAULT
        }

    private fun ellipsizeText(text: String, paint: Paint, maxWidth: Float): String {
        if (paint.measureText(text) <= maxWidth) return text
        var end = text.length
        while (end > 1 && paint.measureText(text.substring(0, end) + "…") > maxWidth) {
            end--
        }
        return text.substring(0, end) + "…"
    }
}
