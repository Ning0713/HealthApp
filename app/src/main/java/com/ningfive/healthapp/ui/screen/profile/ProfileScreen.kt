package com.ningfive.healthapp.ui.screen.profile

import com.ningfive.healthapp.ui.theme.AppIcons
import android.Manifest
import android.content.pm.PackageManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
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
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.ningfive.healthapp.data.ai.AiProviderPreset
import com.ningfive.healthapp.data.ai.AiVisionConfig
import com.ningfive.healthapp.data.update.AppReleaseInfo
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
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding(),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            // Personal Hero Card
            item(key = "user_hero") {
                HealthCard {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Box(
                                modifier = Modifier
                                    .size(54.dp)
                                    .clip(CircleShape)
                                    .background(HealthColors.SoftGreenBg),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(Icons.Rounded.Person, contentDescription = null, tint = HealthColors.PrimaryGreen, modifier = Modifier.size(30.dp))
                            }
                            Spacer(Modifier.width(12.dp))
                            Column {
                                Text(settings.nickname, fontSize = 18.sp, fontWeight = FontWeight.Bold, color = HealthColors.TextPrimary)
                                Spacer(Modifier.height(2.dp))
                                Text(
                                    text = "${settings.goalMode.label} · 每日预算 ${targets.dailyCalorieBudget} 千卡",
                                    fontSize = 12.sp,
                                    color = HealthColors.PrimaryGreenDeep
                                )
                            }
                        }
                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = HealthColors.SoftGreenBg,
                            modifier = Modifier
                                .clip(RoundedCornerShape(14.dp))
                                .clickable { showPlanSheet = true }
                        ) {
                            Text(
                                text = "编辑计划",
                                fontSize = 12.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = HealthColors.PrimaryGreenDeep,
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                            )
                        }
                    }
                }
            }

            // 6-Dimension Nutrition Target Summary Card
            item(key = "six_dim_targets") {
                HealthCard {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { showPlanSheet = true },
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(AppIcons.Tune, contentDescription = null, tint = HealthColors.PrimaryGreen, modifier = Modifier.size(20.dp))
                            Spacer(Modifier.width(8.dp))
                            Text("我的计划与 6 维营养目标", fontSize = 16.sp, fontWeight = FontWeight.Bold, color = HealthColors.TextPrimary)
                        }
                        Icon(AppIcons.ChevronRight, contentDescription = null, tint = HealthColors.TextMuted)
                    }
                    Spacer(Modifier.height(10.dp))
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

            // AI Vision BYOK Config Card (DeepSeek Default)
            item(key = "ai_vision_config") {
                val aiCfg = settings.aiVisionConfig
                HealthCard {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { showAiConfigSheet = true },
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                            Box(
                                modifier = Modifier
                                    .size(36.dp)
                                    .clip(CircleShape)
                                    .background(HealthColors.SoftGreenBg),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(AppIcons.Sparkle, contentDescription = null, tint = HealthColors.PrimaryGreenDeep, modifier = Modifier.size(20.dp))
                            }
                            Spacer(Modifier.width(10.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Text("AI 视觉识图 API 配置", fontSize = 16.sp, fontWeight = FontWeight.Bold, color = HealthColors.TextPrimary)
                                    Spacer(Modifier.width(6.dp))
                                    Surface(
                                        shape = RoundedCornerShape(8.dp),
                                        color = if (aiCfg.isConfigured) HealthColors.SoftGreenBg else Color(0xFFFFF8E7)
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
                                    text = "${aiCfg.providerPreset.shortName} · 模型：${aiCfg.modelName}",
                                    fontSize = 12.sp,
                                    color = HealthColors.TextSecondary
                                )
                            }
                        }
                        Icon(AppIcons.ChevronRight, contentDescription = null, tint = HealthColors.TextMuted)
                    }
                    Spacer(Modifier.height(10.dp))
                    Text(
                        text = "支持拍照识热量、营养成分表自动换算入库、配料表风险评分；默认优先预置 DeepSeek（deepseek-flash），也兼容通义千问/智谱/豆包/OpenAI。",
                        fontSize = 11.sp,
                        color = HealthColors.TextMuted
                    )
                    Spacer(Modifier.height(10.dp))
                    Button(
                        onClick = { showAiConfigSheet = true },
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(16.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = HealthColors.PrimaryGreen)
                    ) {
                        Icon(AppIcons.PhotoCamera, contentDescription = null, tint = Color.White, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text(
                            text = if (aiCfg.isConfigured) "管理 API Key / 切换模型 / 测速" else "填入 DeepSeek 或其他视觉 API Key",
                            color = Color.White,
                            fontSize = 13.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                }
            }

            // Workout File Import Card (.tcx / .gpx)
            item(key = "workout_file_import") {
                HealthCard {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Box(
                            modifier = Modifier
                                .size(36.dp)
                                .clip(CircleShape)
                                .background(HealthColors.WaterSoftBg),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(AppIcons.DirectionsRun, contentDescription = null, tint = HealthColors.WaterBlue, modifier = Modifier.size(20.dp))
                        }
                        Spacer(Modifier.width(10.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text("运动记录文件导入", fontSize = 16.sp, fontWeight = FontWeight.Bold, color = HealthColors.TextPrimary)
                            Text(
                                text = "支持 .tcx / .gpx 轨迹与运动文件（自动解析热量、距离与去重）",
                                fontSize = 11.sp,
                                color = HealthColors.TextSecondary
                            )
                        }
                    }

                    Spacer(Modifier.height(10.dp))

                    Button(
                        onClick = {
                            importWorkoutFileLauncher.launch(arrayOf("*/*"))
                        },
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(16.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = HealthColors.WaterBlue)
                    ) {
                        Icon(AppIcons.FileUpload, contentDescription = null, tint = Color.White, modifier = Modifier.size(17.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("从 .tcx / .gpx 运动文件导入", fontSize = 13.sp, color = Color.White, fontWeight = FontWeight.SemiBold)
                    }
                }
            }

            // Preferences & Reminders Card
            item(key = "prefs_card") {
                HealthCard {
                    Text("日常偏好与提醒", fontSize = 16.sp, fontWeight = FontWeight.Bold, color = HealthColors.TextPrimary)
                    Spacer(Modifier.height(8.dp))

                    SettingSwitchRow(
                        title = "运动消耗计入当日可吃预算",
                        subtitle = "开启后：还可以吃 = 每日预算 - 摄入 + 运动消耗",
                        checked = settings.includeExerciseInBudget,
                        onCheckedChange = { viewModel.saveSettings(settings.copy(includeExerciseInBudget = it)) }
                    )
                    HorizontalDivider(color = HealthColors.SubtleDivider, modifier = Modifier.padding(vertical = 8.dp))

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { showWaterPrefDialog = true }
                            .padding(vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(AppIcons.LocalDrink, contentDescription = null, tint = HealthColors.WaterBlue, modifier = Modifier.size(20.dp))
                            Spacer(Modifier.width(10.dp))
                            Column {
                                Text("喝水目标与快捷水杯", fontSize = 14.sp, color = HealthColors.TextPrimary)
                                Text(
                                    text = "目标 ${settings.dailyWaterGoalMl}ml · 快捷档 ${settings.waterCupPresets.joinToString("/")}",
                                    fontSize = 11.sp,
                                    color = HealthColors.TextMuted
                                )
                            }
                        }
                        Icon(AppIcons.ChevronRight, contentDescription = null, tint = HealthColors.TextMuted)
                    }
                    HorizontalDivider(color = HealthColors.SubtleDivider, modifier = Modifier.padding(vertical = 8.dp))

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
                    HorizontalDivider(color = HealthColors.SubtleDivider, modifier = Modifier.padding(vertical = 8.dp))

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

            // Custom Library + Local Backup Card
            item(key = "library_and_backup") {
                HealthCard {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { showCustomLibraryDialog = true }
                            .padding(vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(AppIcons.Restaurant, contentDescription = null, tint = HealthColors.PrimaryGreen, modifier = Modifier.size(20.dp))
                            Spacer(Modifier.width(10.dp))
                            Column {
                                Text("管理自定义食物与运动库", fontSize = 14.sp, fontWeight = FontWeight.SemiBold, color = HealthColors.TextPrimary)
                                Text(
                                    text = "本地总食物 ${state.totalFoodCount} 项（自建 ${state.customFoods.size} 项）· 自建运动 ${state.customExercises.size} 项",
                                    fontSize = 11.sp,
                                    color = HealthColors.TextMuted
                                )
                            }
                        }
                        Icon(AppIcons.ChevronRight, contentDescription = null, tint = HealthColors.TextMuted)
                    }

                    Spacer(Modifier.height(8.dp))
                    OutlinedButton(
                        onClick = { importFoodPackLauncher.launch(arrayOf("application/json", "*/*")) },
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(16.dp)
                    ) {
                        Icon(AppIcons.FileUpload, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("导入外部 JSON 食物扩展包（自动去重合库）", fontSize = 12.sp)
                    }

                    HorizontalDivider(color = HealthColors.SubtleDivider, modifier = Modifier.padding(vertical = 10.dp))

                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(AppIcons.Backup, contentDescription = null, tint = HealthColors.PrimaryGreenDeep, modifier = Modifier.size(20.dp))
                        Spacer(Modifier.width(8.dp))
                        Text("本地 JSON 数据备份与恢复", fontSize = 15.sp, fontWeight = FontWeight.Bold, color = HealthColors.TextPrimary)
                    }
                    Spacer(Modifier.height(4.dp))
                    Text("所有数据均仅存于本机，换机前可一键导出 JSON 备份文件。", fontSize = 12.sp, color = HealthColors.TextSecondary)
                    Spacer(Modifier.height(10.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Button(
                            onClick = {
                                exportBackupLauncher.launch("health_backup_${LocalDate.now()}.json")
                            },
                            modifier = Modifier.weight(1f),
                            shape = RoundedCornerShape(16.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = HealthColors.PrimaryGreen)
                        ) {
                            Icon(AppIcons.Download, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(5.dp))
                            Text("导出备份", color = Color.White, fontSize = 13.sp)
                        }
                        OutlinedButton(
                            onClick = { importBackupLauncher.launch(arrayOf("application/json", "*/*")) },
                            modifier = Modifier.weight(1f),
                            shape = RoundedCornerShape(16.dp)
                        ) {
                            Icon(AppIcons.FileUpload, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(5.dp))
                            Text("导入恢复", fontSize = 13.sp)
                        }
                    }
                }
            }

            // About & In-App Update Card
            item(key = "about_and_update") {
                val pkgInfo = remember(context) {
                    runCatching {
                        val pkg = context.packageManager.getPackageInfo(context.packageName, 0)
                        (pkg.versionName ?: "2.2.0") to pkg.longVersionCode
                    }.getOrDefault("2.2.0" to 5L)
                }
                val currentVersionName = pkgInfo.first
                val currentVersionCode = pkgInfo.second

                HealthCard {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Box(
                                modifier = Modifier
                                    .size(38.dp)
                                    .clip(CircleShape)
                                    .background(HealthColors.SoftGreenBg),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(AppIcons.Eco, contentDescription = null, tint = HealthColors.PrimaryGreenDeep, modifier = Modifier.size(21.dp))
                            }
                            Spacer(Modifier.width(10.dp))
                            Column {
                                Text("关于 · 轻卡健康", fontSize = 16.sp, fontWeight = FontWeight.Bold, color = HealthColors.TextPrimary)
                                Text(
                                    text = "当前版本 v$currentVersionName (build $currentVersionCode)",
                                    fontSize = 12.sp,
                                    color = HealthColors.PrimaryGreenDeep,
                                    fontWeight = FontWeight.Medium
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

                    Spacer(Modifier.height(10.dp))
                    Text(
                        text = "个人热量管理、6 维营养结构、轻断食追踪与自填 API AI 拍照识图。数据仅存于本机，点击下方按钮可从 GitHub Releases 自动检测并安装新版本。",
                        fontSize = 12.sp,
                        color = HealthColors.TextSecondary
                    )

                    if (!state.updateHintMessage.isNullOrBlank()) {
                        Spacer(Modifier.height(8.dp))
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

                    Spacer(Modifier.height(10.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Button(
                            onClick = { viewModel.checkForUpdates(currentVersionName) },
                            enabled = !state.isCheckingUpdate,
                            modifier = Modifier.weight(1.2f),
                            shape = RoundedCornerShape(16.dp),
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
                            modifier = Modifier.weight(1f),
                            shape = RoundedCornerShape(16.dp)
                        ) {
                            Icon(AppIcons.OpenInNew, contentDescription = null, modifier = Modifier.size(15.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("GitHub 发布页", fontSize = 12.sp)
                        }
                    }
                }
            }

            item(key = "bottom_spacer") { Spacer(Modifier.height(76.dp)) }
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

    if (showCustomLibraryDialog) {
        AlertDialog(
            onDismissRequest = { showCustomLibraryDialog = false },
            title = { Text("自建食物与运动库", fontWeight = FontWeight.Bold) },
            text = {
                Column(
                    modifier = Modifier.verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text("自定义食物 (${state.customFoods.size})", fontWeight = FontWeight.SemiBold, fontSize = 13.sp)
                    if (state.customFoods.isEmpty()) {
                        Text("暂无自定义食物，可在添加饮食页右上角新建。", fontSize = 12.sp, color = HealthColors.TextMuted)
                    } else {
                        state.customFoods.forEach { f ->
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text("${f.name} (${FormatUtils.fmt1(f.kcalPer100g)}千卡/100g)", fontSize = 13.sp, modifier = Modifier.weight(1f))
                                IconButton(onClick = { viewModel.deleteCustomFood(f) }, modifier = Modifier.size(28.dp)) {
                                    Icon(AppIcons.DeleteOutline, contentDescription = "删除", modifier = Modifier.size(18.dp))
                                }
                            }
                        }
                    }
                    HorizontalDivider(color = HealthColors.SubtleDivider)
                    Text("自定义运动 (${state.customExercises.size})", fontWeight = FontWeight.SemiBold, fontSize = 13.sp)
                    if (state.customExercises.isEmpty()) {
                        Text("暂无自定义运动，可在添加运动页右上角新建。", fontSize = 12.sp, color = HealthColors.TextMuted)
                    } else {
                        state.customExercises.forEach { ex ->
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text("${ex.name} (MET ${FormatUtils.fmt1(ex.metValue)})", fontSize = 13.sp, modifier = Modifier.weight(1f))
                                IconButton(onClick = { viewModel.deleteCustomExercise(ex) }, modifier = Modifier.size(28.dp)) {
                                    Icon(AppIcons.DeleteOutline, contentDescription = "删除", modifier = Modifier.size(18.dp))
                                }
                            }
                        }
                    }
                }
            },
            confirmButton = { TextButton(onClick = { showCustomLibraryDialog = false }) { Text("关闭") } }
        )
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
