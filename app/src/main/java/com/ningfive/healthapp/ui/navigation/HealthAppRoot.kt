package com.ningfive.healthapp.ui.navigation

import com.ningfive.healthapp.ui.theme.AppIcons
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.ningfive.healthapp.di.AppContainer
import com.ningfive.healthapp.ui.screen.ai.AiVisionViewModel
import com.ningfive.healthapp.ui.screen.body.BodyProfileScreen
import com.ningfive.healthapp.ui.screen.body.BodyViewModel
import com.ningfive.healthapp.ui.screen.diary.DiaryScreen
import com.ningfive.healthapp.ui.screen.diary.DiaryViewModel
import com.ningfive.healthapp.ui.screen.fasting.FastingScreen
import com.ningfive.healthapp.ui.screen.fasting.FastingViewModel
import com.ningfive.healthapp.ui.screen.profile.ProfileScreen
import com.ningfive.healthapp.ui.screen.profile.ProfileViewModel
import com.ningfive.healthapp.ui.screen.stats.StatsScreen
import com.ningfive.healthapp.ui.screen.stats.StatsViewModel
import com.ningfive.healthapp.ui.theme.HealthColors

enum class MainTab(val label: String, val icon: ImageVector) {
    DIARY("热量记录", AppIcons.Restaurant),
    FASTING("轻断食", AppIcons.Schedule),
    BODY("身体档案", AppIcons.AutoGraph),
    STATS("数据统计", AppIcons.BarChart),
    PROFILE("我的", Icons.Rounded.Person)
}

@Composable
fun HealthAppRoot(container: AppContainer) {
    var currentTab by rememberSaveable { mutableStateOf(MainTab.DIARY) }
    var openAiConfigSignal by rememberSaveable { mutableIntStateOf(0) }

    val diaryVm: DiaryViewModel = viewModel(factory = DiaryViewModel.factory(container))
    val aiVisionVm: AiVisionViewModel = viewModel(factory = AiVisionViewModel.factory(container))
    val fastingVm: FastingViewModel = viewModel(factory = FastingViewModel.factory(container))
    val bodyVm: BodyViewModel = viewModel(factory = BodyViewModel.factory(container))
    val statsVm: StatsViewModel = viewModel(factory = StatsViewModel.factory(container))
    val profileVm: ProfileViewModel = viewModel(factory = ProfileViewModel.factory(container))

    Scaffold(
        containerColor = HealthColors.PageBg,
        bottomBar = {
            NavigationBar(
                containerColor = Color.White,
                tonalElevation = 2.dp
            ) {
                MainTab.entries.forEach { tab ->
                    val selected = tab == currentTab
                    NavigationBarItem(
                        selected = selected,
                        onClick = { currentTab = tab },
                        icon = {
                            Icon(
                                imageVector = tab.icon,
                                contentDescription = tab.label
                            )
                        },
                        label = {
                            Text(
                                text = tab.label,
                                fontSize = 11.sp,
                                fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal
                            )
                        },
                        colors = NavigationBarItemDefaults.colors(
                            selectedIconColor = HealthColors.PrimaryGreen,
                            selectedTextColor = HealthColors.PrimaryGreen,
                            indicatorColor = HealthColors.SoftGreenBg,
                            unselectedIconColor = HealthColors.TextSecondary,
                            unselectedTextColor = HealthColors.TextSecondary
                        )
                    )
                }
            }
        }
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(bottom = innerPadding.calculateBottomPadding())
        ) {
            when (currentTab) {
                MainTab.DIARY -> DiaryScreen(
                    viewModel = diaryVm,
                    aiVisionViewModel = aiVisionVm,
                    container = container,
                    onNavigateToFasting = { currentTab = MainTab.FASTING },
                    onNavigateToHealthSync = { currentTab = MainTab.PROFILE },
                    onNavigateToAiConfig = {
                        openAiConfigSignal += 1
                        currentTab = MainTab.PROFILE
                    }
                )
                MainTab.FASTING -> FastingScreen(viewModel = fastingVm)
                MainTab.BODY -> BodyProfileScreen(viewModel = bodyVm)
                MainTab.STATS -> StatsScreen(viewModel = statsVm)
                MainTab.PROFILE -> ProfileScreen(
                    viewModel = profileVm,
                    container = container,
                    openAiConfigSignal = openAiConfigSignal
                )
            }
        }
    }
}
