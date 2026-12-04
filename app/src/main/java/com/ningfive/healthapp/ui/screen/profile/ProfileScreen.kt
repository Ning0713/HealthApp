package com.ningfive.healthapp.ui.screen.profile

import com.ningfive.healthapp.ui.theme.AppIcons
import android.Manifest
import android.content.pm.PackageManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.ningfive.healthapp.data.ai.AiProviderPreset
import com.ningfive.healthapp.data.ai.AiVisionConfig
import com.ningfive.healthapp.data.update.AppReleaseInfo
import com.ningfive.healthapp.ui.components.ConfirmNewExercisesToLibraryDialog
import com.ningfive.healthapp.ui.components.NewExerciseLibraryDraft
import com.ningfive.healthapp.di.AppContainer
import com.ningfive.healthapp.domain.calculator.CalorieCalculator
import com.ningfive.healthapp.domain.model.ActivityLevel
import com.ningfive.healthapp.domain.model.Gender
import com.ningfive.healthapp.domain.model.GoalMode
import com.ningfive.healthapp.domain.model.NutritionRange
import com.ningfive.healthapp.domain.model.NutritionTargets
import com.ningfive.healthapp.domain.model.UserProfileSettings
import com.ningfive.healthapp.ui.theme.FormatUtils
import com.ningfive.healthapp.ui.theme.HealthCard
import com.ningfive.healthapp.ui.theme.HealthColors
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.time.LocalDate

@Composable
fun ProfileScreen(
    viewModel: ProfileViewModel,
    container: AppContainer,
    openAiConfigSignal: Int = 0
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val snackbarHostState = remember { SnackbarHostState() }

    var showPlanSheet by remember { mutableStateOf(false) }
    var showAiConfigSheet by remember { mutableStateOf(false) }
    var showWaterPrefDialog by remember { mutableStateOf(false) }
    var showFontScaleSheet by remember { mutableStateOf(false) }
    var showCustomLibraryDialog by remember { mutableStateOf(false) }

    LaunchedEffect(openAiConfigSignal) {
        if (openAiConfigSignal > 0) {
            showAiConfigSheet = true
        }
    }

    val notifPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { }

    val exportBackupLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/json")
    ) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        scope.launch {
            runCatching {
                val json = viewModel.exportBackupJson()
                withContext(Dispatchers.IO) {
                    context.contentResolver.openOutputStream(uri)?.use { out ->
                        out.write(json.toByteArray(Charsets.UTF_8))
                    }
                }
            }.onSuccess {
                snackbarHostState.showSnackbar("本地备份导出成功")
            }.onFailure {
                snackbarHostState.showSnackbar("导出失败：${it.localizedMessage}")
            }
        }
    }

    val importBackupLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        scope.launch {
            val text = withContext(Dispatchers.IO) {
                context.contentResolver.openInputStream(uri)?.bufferedReader()?.use { it.readText() }
            }
            if (!text.isNullOrBlank()) {
                viewModel.importBackupJson(text)
            }
        }
    }

    val importWorkoutFileLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        scope.launch {
            val text = withContext(Dispatchers.IO) {
                context.contentResolver.openInputStream(uri)?.bufferedReader()?.use { it.readText() }
            }
            if (!text.isNullOrBlank()) {
                viewModel.importWorkoutXml(text)
            }
        }
    }

    val importFoodPackLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        scope.launch {
            val text = withContext(Dispatchers.IO) {
                context.contentResolver.openInputStream(uri)?.bufferedReader()?.use { it.readText() }
            }
            if (!text.isNullOrBlank()) {
                viewModel.importFoodPackJson(text)
            }
        }
    }

    LaunchedEffect(state.statusMessage) {
        val msg = state.statusMessage ?: return@LaunchedEffect
        snackbarHostState.showSnackbar(msg)
        viewModel.clearMessage()
    }

    val settings = state.settings
    val targets = settings.nutritionTargets

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(HealthColors.PageBg)
    ) {
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(bottom = 96.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // 1. Mint-Green Gradient Personal Hero Banner
            item(key = "user_hero") {
                ProfileHeroBanner(
                    nickname = settings.nickname,
                    goalLabel = settings.goalMode.label,
                    dailyBudget = targets.dailyCalorieBudget,
                    latestWeightKg = state.latestWeightKg,
                    totalFoodCount = state.totalFoodCount,
                    onEditPlan = { showPlanSheet = true }
                )
            }

            // Section 1: Nutrition & AI
            item(key = "sec_nutrition_ai") {
                ProfileSectionTitle("营养目标与 AI 助手")
            }

            // 6-Dimension Nutrition Target Summary Card
            item(key = "six_dim_targets") {
                HealthCard(modifier = Modifier.padding(horizontal = 16.dp), contentPadding = 14.dp) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { showPlanSheet = true },
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            IconBadge(AppIcons.Tune, HealthColors.PrimaryGreen, HealthColors.SoftGreenBg)
                            Spacer(Modifier.width(10.dp))
                            Column {
                                Text("6 维每日营养目标", fontSize = 15.sp, fontWeight = FontWeight.Bold, color = HealthColors.TextPrimary)
                                Text("点击按 BMR/TDEE 重算或手动微调区间", fontSize = 11.sp, color = HealthColors.TextMuted)
                            }
                        }
                        Icon(AppIcons.ChevronRight, contentDescription = null, tint = HealthColors.TextMuted)
                    }
                    Spacer(Modifier.height(12.dp))
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        TargetMiniPill("脂肪", "${FormatUtils.fmt1(targets.fatRange.minG)}~${FormatUtils.fmt1(targets.fatRange.maxG)}g", HealthColors.NutriFatYellow, Modifier.weight(1f))
                        TargetMiniPill("碳水", "${FormatUtils.fmt1(targets.carbsRange.minG)}~${FormatUtils.fmt1(targets.carbsRange.maxG)}g", HealthColors.NutriCarbSky, Modifier.weight(1f))
                        TargetMiniPill("蛋白", "${FormatUtils.fmt1(targets.proteinRange.minG)}~${FormatUtils.fmt1(targets.proteinRange.maxG)}g", HealthColors.NutriProteinIndigo, Modifier.weight(1f))
                    }
                    Spacer(Modifier.height(8.dp))
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        TargetMiniPill("纤维", "${FormatUtils.fmt1(targets.fiberRange.minG)}~${FormatUtils.fmt1(targets.fiberRange.maxG)}g", HealthColors.NutriFiberLime, Modifier.weight(1f))
                        TargetMiniPill("矿物质", "${FormatUtils.fmt1(targets.mineralsRange.minG)}~${FormatUtils.fmt1(targets.mineralsRange.maxG)}g", HealthColors.NutriMineralPurple, Modifier.weight(1f))
                        TargetMiniPill("维生素", "${FormatUtils.fmt1(targets.vitaminsRange.minG)}~${FormatUtils.fmt1(targets.vitaminsRange.maxG)}g", HealthColors.NutriVitaminGreen, Modifier.weight(1f))
                    }
                }
            }

            // AI Vision BYOK Config Card (compact, refined)
            item(key = "ai_vision_config") {
                val aiCfg = settings.aiVisionConfig
                HealthCard(modifier = Modifier.padding(horizontal = 16.dp), contentPadding = 14.dp) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { showAiConfigSheet = true },
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                            IconBadge(AppIcons.Sparkle, HealthColors.PrimaryGreenDeep, HealthColors.SoftGreenBg)
                            Spacer(Modifier.width(10.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Text("AI 视觉识图接口", fontSize = 15.sp, fontWeight = FontWeight.Bold, color = HealthColors.TextPrimary)
                                    Spacer(Modifier.width(6.dp))
                                    Surface(
                                        shape = RoundedCornerShape(8.dp),
                                        color = if (aiCfg.isConfigured) HealthColors.SoftGreenBg else Color(0xFFFFF6E0)
                                    ) {
                                        Text(
                                            text = if (aiCfg.isConfigured) "已就绪" else "待填入Key",
                                            fontSize = 10.sp,
                                            fontWeight = FontWeight.Bold,
                                            color = if (aiCfg.isConfigured) HealthColors.PrimaryGreenDeep else HealthColors.StatusOrange,
                                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                        )
                                    }
                                }
                                Spacer(Modifier.height(2.dp))
                                Text(
                                    text = "${aiCfg.providerPreset.shortName} · ${aiCfg.modelName}",
                                    fontSize = 12.sp,
                                    color = HealthColors.TextSecondary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                        Spacer(Modifier.width(8.dp))
                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = if (aiCfg.isConfigured) HealthColors.SoftGreenBg else HealthColors.PrimaryGreen,
                            modifier = Modifier
                                .clip(RoundedCornerShape(14.dp))
                                .clickable { showAiConfigSheet = true }
                        ) {
                            Text(
                                text = if (aiCfg.isConfigured) "管理" else "去配置",
                                fontSize = 12.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = if (aiCfg.isConfigured) HealthColors.PrimaryGreenDeep else Color.White,
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                            )
                        }
                    }
                }
            }

            // Section 2: Data, Custom Library & Backup
            item(key = "sec_data") {
                ProfileSectionTitle("食物库与数据管理")
            }

            // Consolidated Library & Import Card
            item(key = "library_and_imports") {
                HealthCard(modifier = Modifier.padding(horizontal = 16.dp), contentPadding = 14.dp) {
                    ProfileActionRow(
                        icon = AppIcons.Restaurant,
                        iconTint = HealthColors.PrimaryGreenDeep,
                        iconBg = HealthColors.SoftGreenBg,
                        title = "自定义食物与运动库",
                        subtitle = "自建食物 ${state.customFoods.size} 项 · 自建运动 ${state.customExercises.size} 项（可编辑/新建）",
                        onClick = { showCustomLibraryDialog = true }
                    )
                    HorizontalDivider(color = HealthColors.SubtleDivider, modifier = Modifier.padding(vertical = 10.dp))
                    ProfileActionRow(
                        icon = AppIcons.DirectionsRun,
                        iconTint = HealthColors.WaterBlue,
                        iconBg = HealthColors.WaterSoftBg,
                        title = "导入 .tcx / .gpx 运动文件",
                        subtitle = "自动解析运动时长、热量与里程并去重",
                        onClick = { importWorkoutFileLauncher.launch(arrayOf("*/*")) }
                    )
                    HorizontalDivider(color = HealthColors.SubtleDivider, modifier = Modifier.padding(vertical = 10.dp))
                    ProfileActionRow(
                        icon = AppIcons.FileUpload,
                        iconTint = HealthColors.NutriMineralPurple,
                        iconBg = Color(0xFFF3F0FF),
                        title = "导入外部 JSON 食物扩展包",
                        subtitle = "批量扩充本地食物库（${state.totalFoodCount} 项），自动去重",
                        onClick = { importFoodPackLauncher.launch(arrayOf("application/json", "*/*")) }
                    )
                }
            }

            // Local Backup Card
            item(key = "local_backup") {
                HealthCard(modifier = Modifier.padding(horizontal = 16.dp), contentPadding = 14.dp) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        IconBadge(AppIcons.Backup, HealthColors.PrimaryGreenDeep, HealthColors.SoftGreenBg)
                        Spacer(Modifier.width(10.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text("本地 JSON 数据备份与恢复", fontSize = 15.sp, fontWeight = FontWeight.Bold, color = HealthColors.TextPrimary)
                            Text("仅存于本机，导出时自动清空 API Key 脱敏", fontSize = 11.sp, color = HealthColors.TextMuted)
                        }
                    }
                    Spacer(Modifier.height(12.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Button(
                            onClick = {
                                exportBackupLauncher.launch("health_backup_${LocalDate.now()}.json")
                            },
                            modifier = Modifier.weight(1f).height(42.dp),
                            shape = RoundedCornerShape(14.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = HealthColors.PrimaryGreen)
                        ) {
                            Icon(AppIcons.Download, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(5.dp))
                            Text("导出备份", color = Color.White, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                        }
                        OutlinedButton(
                            onClick = { importBackupLauncher.launch(arrayOf("application/json", "*/*")) },
                            modifier = Modifier.weight(1f).height(42.dp),
                            shape = RoundedCornerShape(14.dp)
                        ) {
                            Icon(AppIcons.FileUpload, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(5.dp))
                            Text("导入恢复", fontSize = 13.sp, fontWeight = FontWeight.Medium)
                        }
                    }
                }
            }

            // Section 3: Preferences & Reminders
            item(key = "sec_prefs") {
                ProfileSectionTitle("日常偏好与提醒")
            }

            item(key = "prefs_card") {
                HealthCard(modifier = Modifier.padding(horizontal = 16.dp), contentPadding = 14.dp) {
                    SettingSwitchRow(
                        title = "运动消耗计入当日可吃预算",
                        subtitle = "开启后：还可以吃 = 每日预算 - 摄入 + 运动消耗",
                        checked = settings.includeExerciseInBudget,
                        onCheckedChange = { viewModel.saveSettings(settings.copy(includeExerciseInBudget = it)) }
                    )
                    HorizontalDivider(color = HealthColors.SubtleDivider, modifier = Modifier.padding(vertical = 10.dp))

                    ProfileActionRow(
                        icon = AppIcons.LocalDrink,
                        iconTint = HealthColors.WaterBlue,
                        iconBg = HealthColors.WaterSoftBg,
                        title = "喝水目标与快捷水杯",
                        subtitle = "目标 ${settings.dailyWaterGoalMl}ml · 快捷档 ${settings.waterCupPresets.joinToString("/")}",
                        onClick = { showWaterPrefDialog = true }
                    )
                    HorizontalDivider(color = HealthColors.SubtleDivider, modifier = Modifier.padding(vertical = 10.dp))

                    ProfileActionRow(
                        icon = AppIcons.TextFields,
                        iconTint = HealthColors.PrimaryGreenDeep,
                        iconBg = HealthColors.SoftGreenBg,
                        title = "应用内字体大小",
                        subtitle = "当前 ${formatFontScaleLabel(settings.appFontScale)} · 支持微调与一键默认",
                        onClick = { showFontScaleSheet = true }
                    )
                    HorizontalDivider(color = HealthColors.SubtleDivider, modifier = Modifier.padding(vertical = 10.dp))

                    SettingSwitchRow(
                        title = "轻断食目标达成提醒",
                        subtitle = "到达计划结束时间发送本地通知",
                        checked = settings.fastingReminderEnabled,
                        onCheckedChange = { enabled ->
                            if (enabled && ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED) {
                                notifPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                            }
                            viewModel.saveSettings(settings.copy(fastingReminderEnabled = enabled))
                        }
                    )
                    HorizontalDivider(color = HealthColors.SubtleDivider, modifier = Modifier.padding(vertical = 10.dp))

                    SettingSwitchRow(
                        title = "白天定时喝水提醒",
                        subtitle = "09:00 ~ 21:00 每 2 小时温和提醒补水",
                        checked = settings.waterReminderEnabled,
                        onCheckedChange = { enabled ->
                            if (enabled && ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED) {
                                notifPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                            }
                            viewModel.saveSettings(settings.copy(waterReminderEnabled = enabled))
                        }
                    )
                }
            }

            // Section 4: About & In-App Update
            item(key = "sec_about") {
                ProfileSectionTitle("关于应用")
            }

            item(key = "about_and_update") {
                val pkgInfo = remember(context) {
                    runCatching {
                        val pkg = context.packageManager.getPackageInfo(context.packageName, 0)
                        (pkg.versionName ?: "2.3.0") to pkg.longVersionCode
                    }.getOrDefault("2.3.0" to 8L)
                }
                val currentVersionName = pkgInfo.first
                val currentVersionCode = pkgInfo.second

                HealthCard(modifier = Modifier.padding(horizontal = 16.dp), contentPadding = 14.dp) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            IconBadge(AppIcons.Eco, HealthColors.PrimaryGreenDeep, HealthColors.SoftGreenBg)
                            Spacer(Modifier.width(10.dp))
                            Column {
                                Text("轻卡健康", fontSize = 16.sp, fontWeight = FontWeight.Bold, color = HealthColors.TextPrimary)
                                Text(
                                    text = "当前版本 v$currentVersionName (build $currentVersionCode)",
                                    fontSize = 12.sp,
                                    color = HealthColors.TextSecondary
                                )
                            }
                        }
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = HealthColors.SoftGreenBg
                        ) {
                            Text(
                                text = "v$currentVersionName",
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold,
                                color = HealthColors.PrimaryGreenDeep,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                            )
                        }
                    }

                    if (!state.updateHintMessage.isNullOrBlank()) {
                        Spacer(Modifier.height(10.dp))
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = HealthColors.PageBg,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = state.updateHintMessage!!,
                                fontSize = 12.sp,
                                color = HealthColors.PrimaryGreenDeep,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp)
                            )
                        }
                    }

                    Spacer(Modifier.height(12.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Button(
                            onClick = { viewModel.checkForUpdates(currentVersionName) },
                            enabled = !state.isCheckingUpdate,
                            modifier = Modifier.weight(1.2f).height(42.dp),
                            shape = RoundedCornerShape(14.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = HealthColors.PrimaryGreen)
                        ) {
                            if (state.isCheckingUpdate) {
                                CircularProgressIndicator(modifier = Modifier.size(15.dp), strokeWidth = 2.dp, color = Color.White)
                                Spacer(Modifier.width(6.dp))
                                Text("检测中...", color = Color.White, fontSize = 13.sp)
                            } else {
                                Icon(AppIcons.Sync, contentDescription = null, tint = Color.White, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("检查更新", color = Color.White, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                            }
                        }
                        OutlinedButton(
                            onClick = {
                                runCatching {
                                    context.startActivity(viewModel.updateManager.buildOpenUrlIntent(viewModel.updateManager.releasesPageUrl))
                                }.onFailure {
                                    scope.launch { snackbarHostState.showSnackbar("无法打开浏览器，请手动访问 GitHub Releases") }
                                }
                            },
                            modifier = Modifier.weight(1f).height(42.dp),
                            shape = RoundedCornerShape(14.dp)
                        ) {
                            Icon(AppIcons.OpenInNew, contentDescription = null, modifier = Modifier.size(15.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("GitHub 发布页", fontSize = 12.sp)
                        }
                    }
                }
            }
        }

        SnackbarHost(
            hostState = snackbarHostState,
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .padding(bottom = 84.dp)
        )
    }

    if (showPlanSheet) {
        PlanAndSixDimNutritionSheet(
            settings = settings,
            latestWeightKg = state.latestWeightKg,
            onDismiss = { showPlanSheet = false },
            onSave = { updated ->
                viewModel.saveSettings(updated)
                showPlanSheet = false
            }
        )
    }

    if (showAiConfigSheet) {
        AiVisionConfigSheet(
            currentConfig = settings.aiVisionConfig,
            isTesting = state.isTestingAi,
            testSuccess = state.aiTestResultSuccess,
            testMessage = state.aiTestMessage,
            onTest = { cfg -> viewModel.testAiConnection(cfg) },
            onClearTest = viewModel::clearAiTestResult,
            onDismiss = {
                viewModel.clearAiTestResult()
                showAiConfigSheet = false
            },
            onSave = { cfg ->
                viewModel.saveAiVisionConfig(cfg)
                viewModel.clearAiTestResult()
                showAiConfigSheet = false
            }
        )
    }

    state.availableRelease?.let { release ->
        val currentVersion = remember(context) {
            runCatching {
                context.packageManager.getPackageInfo(context.packageName, 0).versionName ?: "2.2.0"
            }.getOrDefault("2.2.0")
        }
        AppUpdateDialog(
            currentVersion = currentVersion,
            release = release,
            isDownloading = state.isDownloadingUpdate,
            downloadProgress = state.downloadProgress,
            downloadStatusText = state.downloadStatusText,
            downloadedApkReady = state.downloadedApkFile != null,
            downloadError = state.updateDownloadError,
            onStartDownload = { viewModel.startDownloadUpdate(release) },
            onInstallDownloaded = {
                val file = state.downloadedApkFile ?: return@AppUpdateDialog
                if (!context.packageManager.canRequestPackageInstalls()) {
                    scope.launch {
                        snackbarHostState.showSnackbar("请先开启「允许安装未知应用」，返回后再点立即安装")
                    }
                    runCatching {
                        context.startActivity(viewModel.updateManager.buildUnknownSourcesSettingsIntent(context))
                    }
                } else {
                    runCatching {
                        context.startActivity(viewModel.updateManager.buildInstallApkIntent(context, file))
                    }.onFailure { err ->
                        scope.launch { snackbarHostState.showSnackbar("拉起安装器失败：${err.localizedMessage}") }
                    }
                }
            },
            onOpenBrowser = {
                val url = release.apkDownloadUrl ?: release.htmlUrl
                runCatching {
                    context.startActivity(viewModel.updateManager.buildOpenUrlIntent(url))
                }
            },
            onDismiss = viewModel::dismissUpdateDialog
        )
    }

    if (showWaterPrefDialog) {
        var goalText by remember { mutableStateOf(settings.dailyWaterGoalMl.toString()) }
        var cupsText by remember { mutableStateOf(settings.waterCupPresets.joinToString(",")) }
        AlertDialog(
            onDismissRequest = { showWaterPrefDialog = false },
            title = { Text("喝水目标与水杯预设", fontWeight = FontWeight.Bold) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedTextField(
                        value = goalText,
                        onValueChange = { goalText = it },
                        label = { Text("每日喝水目标 (ml)") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true
                    )
                    OutlinedTextField(
                        value = cupsText,
                        onValueChange = { cupsText = it },
                        label = { Text("4 档快捷容量（英文逗号分隔）") },
                        singleLine = true
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        val goal = goalText.toIntOrNull()?.coerceIn(500, 6000) ?: settings.dailyWaterGoalMl
                        val cups = cupsText.split(",").mapNotNull { it.trim().toIntOrNull() }
                            .filter { it in 20..2000 }.take(4).ifEmpty { settings.waterCupPresets }
                        viewModel.saveSettings(settings.copy(dailyWaterGoalMl = goal, waterCupPresets = cups))
                        showWaterPrefDialog = false
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = HealthColors.PrimaryGreen)
                ) { Text("保存") }
            },
            dismissButton = { TextButton(onClick = { showWaterPrefDialog = false }) { Text("取消") } }
        )
    }

    if (showFontScaleSheet) {
        FontScaleSettingsSheet(
            currentScale = settings.appFontScale,
            onApplyScale = { newScale ->
                viewModel.updateAppFontScale(newScale)
                showFontScaleSheet = false
            },
            onDismiss = { showFontScaleSheet = false }
        )
    }

    if (showCustomLibraryDialog) {
        CustomLibrarySheet(
            allFoods = state.allFoods,
            allExercises = state.allExercises,
            customFoods = state.customFoods,
            customExercises = state.customExercises,
            aiConfig = settings.aiVisionConfig,
            onAnalyzeFoodByText = viewModel::analyzeFoodByText,
            onAnalyzeExerciseByText = viewModel::analyzeExerciseByText,
            onOpenAiSettings = {
                showCustomLibraryDialog = false
                showAiConfigSheet = true
            },
            onSaveFood = viewModel::saveCustomFood,
            onCountFoodLogRefs = viewModel::countFoodLogReferences,
            onDeleteFood = viewModel::deleteCustomFood,
            onSaveExercise = viewModel::saveCustomExercise,
            onCountExerciseLogRefs = viewModel::countExerciseLogReferences,
            onDeleteExercise = viewModel::deleteCustomExercise,
            onDismiss = { showCustomLibraryDialog = false }
        )
    }

    state.pendingWorkoutImport?.let { prepared ->
        ConfirmNewExercisesToLibraryDialog(
            drafts = prepared.unmatchedDrafts.map { draft ->
                NewExerciseLibraryDraft(
                    key = draft.sourceSportName,
                    name = draft.name,
                    category = draft.category,
                    metValue = draft.metValue,
                    contextHint = "共 ${draft.recordCount} 条记录"
                )
            },
            allExercises = state.allExercises,
            title = "导入运动前确认归入自建运动库",
            subtitle = "导入文件中包含 ${prepared.unmatchedDrafts.size} 种本地/自建运动库未收录的运动。请确认并可自行调节名称、分类与 MET，归入「自建运动库」后再导入运动列表。",
            confirmButtonText = "确认入库并导入运动",
            onDismiss = viewModel::dismissPendingWorkoutImport,
            onConfirm = viewModel::confirmPendingWorkoutImport
        )
    }
}

@Composable
private fun ProfileHeroBanner(
    nickname: String,
    goalLabel: String,
    dailyBudget: Int,
    latestWeightKg: Float,
    totalFoodCount: Int,
    onEditPlan: () -> Unit
) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .background(
                Brush.verticalGradient(
                    colors = listOf(
                        HealthColors.HeaderMintGreen,
                        Color(0xFF4C9A60)
                    )
                )
            )
    ) {
        Canvas(modifier = Modifier.matchParentSize()) {
            val tint = Color.White.copy(alpha = 0.07f)
            drawCircle(tint, radius = 84.dp.toPx(), center = Offset(size.width * 0.14f, size.height * 0.25f), style = Stroke(3.dp.toPx()))
            drawCircle(tint, radius = 64.dp.toPx(), center = Offset(size.width * 0.88f, size.height * 0.22f), style = Stroke(3.dp.toPx()))
        }

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .statusBarsPadding()
                .padding(horizontal = 16.dp, vertical = 16.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                    Box(
                        modifier = Modifier
                            .size(54.dp)
                            .clip(CircleShape)
                            .background(Color.White.copy(alpha = 0.92f)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            Icons.Rounded.Person,
                            contentDescription = null,
                            tint = HealthColors.PrimaryGreenDeep,
                            modifier = Modifier.size(30.dp)
                        )
                    }
                    Spacer(Modifier.width(12.dp))
                    Column {
                        Text(
                            text = nickname,
                            fontSize = 20.sp,
                            fontWeight = FontWeight.Bold,
                            color = Color.White,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Spacer(Modifier.height(4.dp))
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = Color.White.copy(alpha = 0.22f)
                        ) {
                            Text(
                                text = goalLabel,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = Color.White,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                            )
                        }
                    }
                }
                Spacer(Modifier.width(8.dp))
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = Color.White.copy(alpha = 0.22f),
                    border = BorderStroke(1.dp, Color.White.copy(alpha = 0.35f)),
                    modifier = Modifier
                        .clip(RoundedCornerShape(16.dp))
                        .clickable { onEditPlan() }
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(AppIcons.Edit, contentDescription = null, tint = Color.White, modifier = Modifier.size(14.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("编辑计划", fontSize = 12.sp, fontWeight = FontWeight.SemiBold, color = Color.White)
                    }
                }
            }

            Spacer(Modifier.height(14.dp))

            // 3-metric overview strip
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = Color.White.copy(alpha = 0.16f),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 10.dp, horizontal = 8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    HeroStatCell("每日预算", "$dailyBudget", "千卡", Modifier.weight(1f))
                    Box(Modifier.width(1.dp).height(26.dp).background(Color.White.copy(alpha = 0.25f)))
                    HeroStatCell("当前体重", FormatUtils.fmt1(latestWeightKg), "kg", Modifier.weight(1f))
                    Box(Modifier.width(1.dp).height(26.dp).background(Color.White.copy(alpha = 0.25f)))
                    HeroStatCell("本地食物库", "$totalFoodCount", "项", Modifier.weight(1f))
                }
            }
        }
    }
}

@Composable
private fun HeroStatCell(label: String, value: String, unit: String, modifier: Modifier = Modifier) {
    Column(modifier = modifier, horizontalAlignment = Alignment.CenterHorizontally) {
        Row(verticalAlignment = Alignment.Bottom) {
            Text(value, fontSize = 17.sp, fontWeight = FontWeight.Bold, color = Color.White)
            Spacer(Modifier.width(2.dp))
            Text(unit, fontSize = 10.sp, color = Color.White.copy(alpha = 0.82f), modifier = Modifier.padding(bottom = 2.dp))
        }
        Spacer(Modifier.height(2.dp))
        Text(label, fontSize = 11.sp, color = Color.White.copy(alpha = 0.78f))
    }
}

@Composable
private fun ProfileSectionTitle(title: String) {
    Text(
        text = title,
        fontSize = 12.sp,
        fontWeight = FontWeight.Bold,
        color = HealthColors.TextSecondary,
        modifier = Modifier.padding(start = 22.dp, top = 4.dp)
    )
}

@Composable
private fun IconBadge(icon: ImageVector, tint: Color, bg: Color) {
    Box(
        modifier = Modifier
            .size(36.dp)
            .clip(RoundedCornerShape(11.dp))
            .background(bg),
        contentAlignment = Alignment.Center
    ) {
        Icon(icon, contentDescription = null, tint = tint, modifier = Modifier.size(19.dp))
    }
}

@Composable
private fun ProfileActionRow(
    icon: ImageVector,
    iconTint: Color,
    iconBg: Color,
    title: String,
    subtitle: String,
    onClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable { onClick() }
            .padding(vertical = 2.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
            IconBadge(icon, iconTint, iconBg)
            Spacer(Modifier.width(10.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(title, fontSize = 14.sp, fontWeight = FontWeight.SemiBold, color = HealthColors.TextPrimary)
                Spacer(Modifier.height(1.dp))
                Text(subtitle, fontSize = 11.sp, color = HealthColors.TextMuted, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
        }
        Icon(AppIcons.ChevronRight, contentDescription = null, tint = HealthColors.TextMuted)
    }
}

private fun formatFontScaleLabel(scale: Float): String {
    val pct = kotlin.math.round(UserProfileSettings.clampFontScale(scale) * 100f).toInt()
    val tag = when {
        pct < 95 -> "偏小"
        pct == 100 -> "标准默认"
        pct <= 105 -> "标准"
        pct <= 115 -> "舒适偏大"
        else -> "大号"
    }
    return "$tag · ${pct}%"
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun FontScaleSettingsSheet(
    currentScale: Float,
    onApplyScale: (Float) -> Unit,
    onDismiss: () -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var draftScale by remember(currentScale) {
        mutableFloatStateOf(UserProfileSettings.clampFontScale(currentScale))
    }
    val pct = kotlin.math.round(draftScale * 100f).toInt()
    val isDefault = pct == 100

    // Compute accurate preview density by factoring out current applied scale first
    val currentDensity = LocalDensity.current
    val safeApplied = UserProfileSettings.clampFontScale(currentScale)
    val baseSystemFontScale = (currentDensity.fontScale / safeApplied).coerceIn(0.65f, 1.80f)
    val previewDensity = remember(currentDensity.density, baseSystemFontScale, draftScale) {
        Density(
            density = currentDensity.density,
            fontScale = (baseSystemFontScale * draftScale).coerceIn(0.70f, 1.65f)
        )
    }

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
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Text(
                        text = "应用内字体大小",
                        fontSize = 18.sp,
                        fontWeight = FontWeight.Bold,
                        color = HealthColors.TextPrimary
                    )
                    Text(
                        text = "自由适配不同机型屏幕与视觉习惯，仅影响本软件",
                        fontSize = 11.sp,
                        color = HealthColors.TextMuted
                    )
                }
                IconButton(onClick = onDismiss) {
                    Icon(Icons.Rounded.Close, contentDescription = "关闭")
                }
            }

            // Real-time preview card using previewDensity
            Surface(
                shape = RoundedCornerShape(18.dp),
                color = Color.White,
                border = BorderStroke(1.dp, HealthColors.CardBorder),
                modifier = Modifier.fillMaxWidth()
            ) {
                CompositionLocalProvider(LocalDensity provides previewDensity) {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "实时字号预览",
                                fontSize = 12.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = HealthColors.PrimaryGreenDeep
                            )
                            Surface(
                                shape = RoundedCornerShape(8.dp),
                                color = HealthColors.SoftGreenBg
                            ) {
                                Text(
                                    text = formatFontScaleLabel(draftScale),
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = HealthColors.PrimaryGreenDeep,
                                    modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
                                )
                            }
                        }
                        HorizontalDivider(color = HealthColors.SubtleDivider)
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "米村拌饭 · 石锅拌饭",
                                    fontSize = 15.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = HealthColors.TextPrimary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Spacer(Modifier.height(2.dp))
                                Text(
                                    text = "1份 (420g) · 碳水82g 蛋白24g 脂肪20g",
                                    fontSize = 12.sp,
                                    color = HealthColors.TextSecondary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            Spacer(Modifier.width(8.dp))
                            Column(horizontalAlignment = Alignment.End) {
                                Text(
                                    text = "620",
                                    fontSize = 17.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = HealthColors.PrimaryGreen
                                )
                                Text("+千卡", fontSize = 10.sp, color = HealthColors.PrimaryGreen)
                            }
                        }
                    }
                }
            }

            // Quick preset chips
            val presets = listOf(
                0.85f to "偏小 85%",
                1.00f to "默认 100%",
                1.10f to "偏大 110%",
                1.20f to "大号 120%"
            )
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                presets.forEach { (presetVal, label) ->
                    val selected = kotlin.math.abs(draftScale - presetVal) < 0.025f
                    FilterChip(
                        selected = selected,
                        onClick = { draftScale = presetVal },
                        label = { Text(label, fontSize = 12.sp) }
                    )
                }
            }

            // Fine-grained 5% stepped slider (80% ~ 130%)
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("A-", fontSize = 13.sp, fontWeight = FontWeight.Bold, color = HealthColors.TextSecondary)
                    Text(
                        text = if (isDefault) "100%（系统默认比例）" else "${pct}%",
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Bold,
                        color = HealthColors.PrimaryGreenDeep
                    )
                    Text("A+", fontSize = 17.sp, fontWeight = FontWeight.Bold, color = HealthColors.TextPrimary)
                }
                Slider(
                    value = draftScale,
                    onValueChange = { raw ->
                        val stepped = (kotlin.math.round(raw * 20f) / 20f)
                        draftScale = UserProfileSettings.clampFontScale(stepped)
                    },
                    valueRange = UserProfileSettings.MIN_APP_FONT_SCALE..UserProfileSettings.MAX_APP_FONT_SCALE,
                    steps = 9,
                    colors = SliderDefaults.colors(
                        thumbColor = HealthColors.PrimaryGreen,
                        activeTrackColor = HealthColors.PrimaryGreen,
                        inactiveTrackColor = HealthColors.SegmentedBg
                    ),
                    modifier = Modifier.fillMaxWidth()
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedButton(
                    onClick = { onApplyScale(UserProfileSettings.DEFAULT_APP_FONT_SCALE) },
                    modifier = Modifier.weight(1f).height(46.dp),
                    shape = RoundedCornerShape(22.dp)
                ) {
                    Text("一键恢复默认", fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                }
                Button(
                    onClick = { onApplyScale(draftScale) },
                    modifier = Modifier.weight(1.2f).height(46.dp),
                    shape = RoundedCornerShape(22.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = HealthColors.PrimaryGreen)
                ) {
                    Text("应用字号 (${pct}%)", color = Color.White, fontSize = 13.sp, fontWeight = FontWeight.Bold)
                }
            }

            Spacer(Modifier.height(8.dp))
        }
    }
}

@Composable
private fun TargetMiniPill(label: String, value: String, color: Color, modifier: Modifier = Modifier) {
    Surface(
        shape = RoundedCornerShape(12.dp),
        color = HealthColors.PageBg,
        modifier = modifier
    ) {
        Column(modifier = Modifier.padding(horizontal = 8.dp, vertical = 7.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.width(3.dp).height(10.dp).clip(RoundedCornerShape(2.dp)).background(color))
                Spacer(Modifier.width(4.dp))
                Text(label, fontSize = 11.sp, color = HealthColors.TextSecondary)
            }
            Spacer(Modifier.height(2.dp))
            Text(value, fontSize = 11.sp, fontWeight = FontWeight.Bold, color = HealthColors.TextPrimary, maxLines = 1)
        }
    }
}

@Composable
private fun SettingSwitchRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(title, fontSize = 14.sp, color = HealthColors.TextPrimary)
            Text(subtitle, fontSize = 11.sp, color = HealthColors.TextMuted)
        }
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            colors = SwitchDefaults.colors(checkedTrackColor = HealthColors.PrimaryGreen)
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun PlanAndSixDimNutritionSheet(
    settings: UserProfileSettings,
    latestWeightKg: Float,
    onDismiss: () -> Unit,
    onSave: (UserProfileSettings) -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var nickname by remember { mutableStateOf(settings.nickname) }
    var gender by remember { mutableStateOf(settings.gender) }
    var ageText by remember { mutableStateOf(settings.age.toString()) }
    var heightText by remember { mutableStateOf(FormatUtils.fmt1(settings.heightCm)) }
    var activity by remember { mutableStateOf(settings.activityLevel) }
    var goalMode by remember { mutableStateOf(settings.goalMode) }
    var initWeightText by remember { mutableStateOf(FormatUtils.fmt1(settings.initialWeightKg)) }
    var targetWeightText by remember { mutableStateOf(FormatUtils.fmt1(settings.targetWeightKg)) }

    val t = settings.nutritionTargets
    var budgetText by remember { mutableStateOf(t.dailyCalorieBudget.toString()) }
    var fatMin by remember { mutableStateOf(FormatUtils.fmt1(t.fatRange.minG)) }
    var fatMax by remember { mutableStateOf(FormatUtils.fmt1(t.fatRange.maxG)) }
    var carbMin by remember { mutableStateOf(FormatUtils.fmt1(t.carbsRange.minG)) }
    var carbMax by remember { mutableStateOf(FormatUtils.fmt1(t.carbsRange.maxG)) }
    var proMin by remember { mutableStateOf(FormatUtils.fmt1(t.proteinRange.minG)) }
    var proMax by remember { mutableStateOf(FormatUtils.fmt1(t.proteinRange.maxG)) }
    var fibMin by remember { mutableStateOf(FormatUtils.fmt1(t.fiberRange.minG)) }
    var fibMax by remember { mutableStateOf(FormatUtils.fmt1(t.fiberRange.maxG)) }
    var minMin by remember { mutableStateOf(FormatUtils.fmt1(t.mineralsRange.minG)) }
    var minMax by remember { mutableStateOf(FormatUtils.fmt1(t.mineralsRange.maxG)) }
    var vitMin by remember { mutableStateOf(FormatUtils.fmt1(t.vitaminsRange.minG)) }
    var vitMax by remember { mutableStateOf(FormatUtils.fmt1(t.vitaminsRange.maxG)) }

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
                Text("个人计划与 6 维营养目标", fontSize = 18.sp, fontWeight = FontWeight.Bold, color = HealthColors.TextPrimary)
                IconButton(onClick = onDismiss) { Icon(Icons.Rounded.Close, contentDescription = "关闭") }
            }

            OutlinedTextField(value = nickname, onValueChange = { nickname = it }, label = { Text("昵称") }, singleLine = true, modifier = Modifier.fillMaxWidth())

            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Gender.entries.forEach { g ->
                    FilterChip(selected = gender == g, onClick = { gender = g }, label = { Text(g.label) })
                }
            }

            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(value = ageText, onValueChange = { ageText = it }, label = { Text("年龄") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), singleLine = true, modifier = Modifier.weight(1f))
                OutlinedTextField(value = heightText, onValueChange = { heightText = it }, label = { Text("身高(cm)") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal), singleLine = true, modifier = Modifier.weight(1f))
            }

            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(value = initWeightText, onValueChange = { initWeightText = it }, label = { Text("初始体重(kg)") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal), singleLine = true, modifier = Modifier.weight(1f))
                OutlinedTextField(value = targetWeightText, onValueChange = { targetWeightText = it }, label = { Text("目标体重(kg)") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal), singleLine = true, modifier = Modifier.weight(1f))
            }

            Text("日常活动量", fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
            Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                ActivityLevel.entries.forEach { a ->
                    FilterChip(selected = activity == a, onClick = { activity = a }, label = { Text(a.label, fontSize = 12.sp) })
                }
            }

            Text("身材目标", fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                GoalMode.entries.forEach { m ->
                    FilterChip(selected = goalMode == m, onClick = { goalMode = m }, label = { Text(m.label, fontSize = 12.sp) })
                }
            }

            OutlinedButton(
                onClick = {
                    val rec = CalorieCalculator.calculateRecommendedTargets(
                        gender = gender,
                        weightKg = latestWeightKg,
                        heightCm = heightText.toFloatOrNull() ?: settings.heightCm,
                        age = ageText.toIntOrNull() ?: settings.age,
                        activityLevel = activity,
                        goalMode = goalMode
                    )
                    budgetText = rec.dailyCalorieBudget.toString()
                    fatMin = FormatUtils.fmt1(rec.fatRange.minG); fatMax = FormatUtils.fmt1(rec.fatRange.maxG)
                    carbMin = FormatUtils.fmt1(rec.carbsRange.minG); carbMax = FormatUtils.fmt1(rec.carbsRange.maxG)
                    proMin = FormatUtils.fmt1(rec.proteinRange.minG); proMax = FormatUtils.fmt1(rec.proteinRange.maxG)
                    fibMin = FormatUtils.fmt1(rec.fiberRange.minG); fibMax = FormatUtils.fmt1(rec.fiberRange.maxG)
                    minMin = FormatUtils.fmt1(rec.mineralsRange.minG); minMax = FormatUtils.fmt1(rec.mineralsRange.maxG)
                    vitMin = FormatUtils.fmt1(rec.vitaminsRange.minG); vitMax = FormatUtils.fmt1(rec.vitaminsRange.maxG)
                },
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(16.dp)
            ) {
                Icon(AppIcons.AutoFixHigh, contentDescription = null, modifier = Modifier.size(17.dp))
                Spacer(Modifier.width(6.dp))
                Text("按 BMR/TDEE 自动测算推荐预算与 6 维区间")
            }

            OutlinedTextField(
                value = budgetText,
                onValueChange = { budgetText = it },
                label = { Text("每日预算热量 (千卡)") },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )

            Text("每日 6 维营养参考区间（单位：克）", fontSize = 13.sp, fontWeight = FontWeight.Bold, color = HealthColors.TextPrimary)
            RangeInputRow("脂肪", fatMin, fatMax, { fatMin = it }, { fatMax = it })
            RangeInputRow("碳水化合物", carbMin, carbMax, { carbMin = it }, { carbMax = it })
            RangeInputRow("蛋白质", proMin, proMax, { proMin = it }, { proMax = it })
            RangeInputRow("膳食纤维", fibMin, fibMax, { fibMin = it }, { fibMax = it })
            RangeInputRow("矿物质", minMin, minMax, { minMin = it }, { minMax = it })
            RangeInputRow("维生素", vitMin, vitMax, { vitMin = it }, { vitMax = it })

            Button(
                onClick = {
                    fun range(a: String, b: String, fb: NutritionRange): NutritionRange {
                        val v1 = a.toFloatOrNull()?.coerceAtLeast(0f) ?: fb.minG
                        val v2 = b.toFloatOrNull()?.coerceAtLeast(v1) ?: fb.maxG
                        return NutritionRange(v1, v2)
                    }
                    onSave(
                        settings.copy(
                            nickname = nickname.trim().ifBlank { "健康记录者" },
                            gender = gender,
                            age = ageText.toIntOrNull()?.coerceIn(10, 110) ?: settings.age,
                            heightCm = heightText.toFloatOrNull()?.coerceIn(100f, 240f) ?: settings.heightCm,
                            activityLevel = activity,
                            goalMode = goalMode,
                            initialWeightKg = initWeightText.toFloatOrNull()?.coerceIn(25f, 300f) ?: settings.initialWeightKg,
                            targetWeightKg = targetWeightText.toFloatOrNull()?.coerceIn(25f, 300f) ?: settings.targetWeightKg,
                            nutritionTargets = NutritionTargets(
                                dailyCalorieBudget = budgetText.toIntOrNull()?.coerceIn(800, 6000) ?: t.dailyCalorieBudget,
                                fatRange = range(fatMin, fatMax, t.fatRange),
                                carbsRange = range(carbMin, carbMax, t.carbsRange),
                                proteinRange = range(proMin, proMax, t.proteinRange),
                                fiberRange = range(fibMin, fibMax, t.fiberRange),
                                mineralsRange = range(minMin, minMax, t.mineralsRange),
                                vitaminsRange = range(vitMin, vitMax, t.vitaminsRange)
                            )
                        )
                    )
                },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(50.dp),
                shape = RoundedCornerShape(25.dp),
                colors = ButtonDefaults.buttonColors(containerColor = HealthColors.PrimaryGreen)
            ) {
                Text("保存计划与目标", color = Color.White, fontWeight = FontWeight.Bold)
            }
            Spacer(Modifier.height(10.dp))
        }
    }
}

@Composable
private fun RangeInputRow(
    label: String,
    minVal: String,
    maxVal: String,
    onMinChange: (String) -> Unit,
    onMaxChange: (String) -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Text(label, fontSize = 13.sp, color = HealthColors.TextPrimary, modifier = Modifier.width(74.dp))
        OutlinedTextField(
            value = minVal,
            onValueChange = onMinChange,
            label = { Text("下限") },
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
            singleLine = true,
            modifier = Modifier.weight(1f)
        )
        Text("~", color = HealthColors.TextMuted)
        OutlinedTextField(
            value = maxVal,
            onValueChange = onMaxChange,
            label = { Text("上限") },
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
            singleLine = true,
            modifier = Modifier.weight(1f)
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun AiVisionConfigSheet(
    currentConfig: AiVisionConfig,
    isTesting: Boolean,
    testSuccess: Boolean?,
    testMessage: String?,
    onTest: (AiVisionConfig) -> Unit,
    onClearTest: () -> Unit,
    onDismiss: () -> Unit,
    onSave: (AiVisionConfig) -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var selectedPreset by remember(currentConfig) { mutableStateOf(currentConfig.providerPreset) }
    var baseUrl by remember(currentConfig) { mutableStateOf(currentConfig.baseUrl) }
    var apiKey by remember(currentConfig) { mutableStateOf(currentConfig.apiKey) }
    var modelName by remember(currentConfig) { mutableStateOf(currentConfig.modelName) }
    var showKey by remember { mutableStateOf(false) }

    fun currentDraft() = AiVisionConfig(
        providerId = selectedPreset.name,
        baseUrl = baseUrl.trim(),
        apiKey = apiKey.trim(),
        modelName = modelName.trim()
    )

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
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(AppIcons.Sparkle, contentDescription = null, tint = HealthColors.PrimaryGreenDeep, modifier = Modifier.size(20.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("AI 视觉识图 API 配置", fontSize = 18.sp, fontWeight = FontWeight.Bold, color = HealthColors.TextPrimary)
                }
                IconButton(onClick = onDismiss) { Icon(Icons.Rounded.Close, contentDescription = "关闭") }
            }

            Text("选择服务商预设（优先推荐 DeepSeek）", fontSize = 13.sp, fontWeight = FontWeight.SemiBold, color = HealthColors.TextPrimary)
            Row(
                modifier = Modifier.horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                AiProviderPreset.entries.forEach { preset ->
                    FilterChip(
                        selected = selectedPreset == preset,
                        onClick = {
                            selectedPreset = preset
                            baseUrl = preset.defaultBaseUrl
                            modelName = preset.defaultModel
                            onClearTest()
                        },
                        label = { Text(preset.shortName, fontSize = 12.sp) }
                    )
                }
            }

            Surface(
                shape = RoundedCornerShape(12.dp),
                color = HealthColors.SoftGreenBg,
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(
                    text = selectedPreset.tip,
                    fontSize = 11.sp,
                    color = HealthColors.PrimaryGreenDeep,
                    modifier = Modifier.padding(10.dp)
                )
            }

            OutlinedTextField(
                value = baseUrl,
                onValueChange = {
                    baseUrl = it
                    onClearTest()
                },
                label = { Text("接口地址 Base URL") },
                placeholder = { Text("https://api.deepseek.com") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )

            OutlinedTextField(
                value = modelName,
                onValueChange = {
                    modelName = it
                    onClearTest()
                },
                label = { Text("视觉模型名称（Model ID）") },
                placeholder = { Text("deepseek-flash") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )

            OutlinedTextField(
                value = apiKey,
                onValueChange = {
                    apiKey = it
                    onClearTest()
                },
                label = { Text("API Key（仅存本机，不上传云端）") },
                placeholder = { Text("sk-...") },
                singleLine = true,
                visualTransformation = if (showKey) VisualTransformation.None else PasswordVisualTransformation(),
                trailingIcon = {
                    IconButton(onClick = { showKey = !showKey }) {
                        Icon(
                            imageVector = if (showKey) AppIcons.VisibilityOff else AppIcons.Visibility,
                            contentDescription = if (showKey) "隐藏密钥" else "显示密钥"
                        )
                    }
                },
                modifier = Modifier.fillMaxWidth()
            )

            if (!testMessage.isNullOrBlank()) {
                val ok = testSuccess == true
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = if (ok) HealthColors.SoftGreenBg else Color(0xFFFFF1F1),
                    border = BorderStroke(1.dp, if (ok) HealthColors.PrimaryGreen else HealthColors.StatusRed),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = testMessage,
                        fontSize = 12.sp,
                        color = if (ok) HealthColors.PrimaryGreenDeep else HealthColors.StatusRed,
                        modifier = Modifier.padding(10.dp)
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedButton(
                    onClick = { onTest(currentDraft()) },
                    enabled = !isTesting,
                    modifier = Modifier.weight(1f).height(48.dp),
                    shape = RoundedCornerShape(24.dp)
                ) {
                    if (isTesting) {
                        CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp)
                        Spacer(Modifier.width(6.dp))
                        Text("测试中...", fontSize = 13.sp)
                    } else {
                        Text("测试 API 连通性", fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                    }
                }
                Button(
                    onClick = { onSave(currentDraft()) },
                    modifier = Modifier.weight(1f).height(48.dp),
                    shape = RoundedCornerShape(24.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = HealthColors.PrimaryGreen)
                ) {
                    Text("保存配置", color = Color.White, fontWeight = FontWeight.Bold)
                }
            }

            Text(
                text = "安全承诺：API Key 仅保存在本机 DataStore；当你导出 JSON 备份文件时会自动清空 API Key 字段，避免密钥意外泄露。",
                fontSize = 11.sp,
                color = HealthColors.TextMuted
            )
            Spacer(Modifier.height(10.dp))
        }
    }
}

@Composable
private fun AppUpdateDialog(
    currentVersion: String,
    release: AppReleaseInfo,
    isDownloading: Boolean,
    downloadProgress: Float,
    downloadStatusText: String,
    downloadedApkReady: Boolean,
    downloadError: String?,
    onStartDownload: () -> Unit,
    onInstallDownloaded: () -> Unit,
    onOpenBrowser: () -> Unit,
    onDismiss: () -> Unit
) {
    val sizeText = if (release.apkSizeBytes > 0L) {
        String.format(java.util.Locale.US, "%.1f MB", release.apkSizeBytes / 1048576.0)
    } else ""

    AlertDialog(
        onDismissRequest = { if (!isDownloading) onDismiss() },
        title = {
            Column {
                Text("发现新版本 ${release.tagName}", fontWeight = FontWeight.Bold, fontSize = 18.sp)
                Text(
                    text = listOfNotNull(
                        "当前 v$currentVersion → v${release.versionName}",
                        sizeText.takeIf { it.isNotBlank() },
                        release.publishedAt.takeIf { it.isNotBlank() }
                    ).joinToString(" · "),
                    fontSize = 12.sp,
                    color = HealthColors.PrimaryGreenDeep
                )
            }
        },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = HealthColors.PageBg,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = release.changelog,
                        fontSize = 13.sp,
                        color = HealthColors.TextPrimary,
                        modifier = Modifier.padding(12.dp)
                    )
                }

                if (isDownloading || downloadedApkReady) {
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        LinearProgressIndicator(
                            progress = { downloadProgress.coerceIn(0f, 1f) },
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(7.dp)
                                .clip(RoundedCornerShape(4.dp)),
                            color = HealthColors.PrimaryGreen,
                            trackColor = HealthColors.SegmentedBg
                        )
                        Text(
                            text = downloadStatusText,
                            fontSize = 12.sp,
                            color = HealthColors.PrimaryGreenDeep,
                            fontWeight = FontWeight.Medium
                        )
                    }
                }

                if (!downloadError.isNullOrBlank()) {
                    Text(
                        text = downloadError,
                        fontSize = 12.sp,
                        color = HealthColors.StatusRed
                    )
                }
            }
        },
        confirmButton = {
            when {
                downloadedApkReady -> {
                    Button(
                        onClick = onInstallDownloaded,
                        colors = ButtonDefaults.buttonColors(containerColor = HealthColors.PrimaryGreen)
                    ) {
                        Text("立即安装更新", color = Color.White, fontWeight = FontWeight.Bold)
                    }
                }
                release.apkDownloadUrl != null -> {
                    Button(
                        onClick = onStartDownload,
                        enabled = !isDownloading,
                        colors = ButtonDefaults.buttonColors(containerColor = HealthColors.PrimaryGreen)
                    ) {
                        Text(
                            text = if (isDownloading) "下载中..." else "应用内下载更新",
                            color = Color.White,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
                else -> {
                    Button(
                        onClick = onOpenBrowser,
                        colors = ButtonDefaults.buttonColors(containerColor = HealthColors.PrimaryGreen)
                    ) {
                        Text("前往发布页下载", color = Color.White, fontWeight = FontWeight.Bold)
                    }
                }
            }
        },
        dismissButton = {
            Row {
                TextButton(onClick = onOpenBrowser, enabled = !isDownloading) {
                    Text("浏览器下载", fontSize = 12.sp)
                }
                TextButton(onClick = onDismiss, enabled = !isDownloading) {
                    Text("稍后再说", fontSize = 12.sp)
                }
            }
        }
    )
}
