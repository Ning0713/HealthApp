package com.ningfive.healthapp

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Density
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.ningfive.healthapp.domain.model.UserProfileSettings
import com.ningfive.healthapp.ui.navigation.HealthAppRoot
import com.ningfive.healthapp.ui.theme.HealthAppTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        val app = application as HealthApplication
        setContent {
            val settings by app.container.preferences.settingsFlow
                .collectAsStateWithLifecycle(initialValue = UserProfileSettings())
            val baseDensity = LocalDensity.current
            val appScale = UserProfileSettings.clampFontScale(settings.appFontScale)
            val scaledDensity = remember(baseDensity, appScale) {
                Density(
                    density = baseDensity.density,
                    fontScale = (baseDensity.fontScale * appScale).coerceIn(0.70f, 1.65f)
                )
            }
            CompositionLocalProvider(LocalDensity provides scaledDensity) {
                HealthAppTheme {
                    HealthAppRoot(container = app.container)
                }
            }
        }
    }
}
