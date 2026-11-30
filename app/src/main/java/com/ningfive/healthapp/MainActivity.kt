package com.ningfive.healthapp

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import com.ningfive.healthapp.ui.navigation.HealthAppRoot
import com.ningfive.healthapp.ui.theme.HealthAppTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        val app = application as HealthApplication
        setContent {
            HealthAppTheme {
                HealthAppRoot(container = app.container)
            }
        }
    }
}
