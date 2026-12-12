package com.takakoi.app

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.core.splashscreen.SplashScreen.Companion.installSplashScreen
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.takakoi.app.data.SmsSource
import com.takakoi.app.ui.AppNav
import com.takakoi.app.ui.onboarding.PermissionScreen
import com.takakoi.app.ui.theme.TakaKoiTheme
import kotlinx.coroutines.launch

class MainActivity : ComponentActivity() {
    private val app get() = application as TakaKoiApp
    private var granted by mutableStateOf(false)

    override fun onCreate(savedInstanceState: Bundle?) {
        installSplashScreen()
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            TakaKoiTheme {
                Surface(color = MaterialTheme.colorScheme.background) {
                    if (granted) AppNav() else PermissionScreen(onGranted = { granted = true; syncNow() })
                }
            }
        }
    }

    override fun onStart() {
        super.onStart()
        granted = SmsSource(this).hasPermission()
        if (granted) syncNow()
    }

    private fun syncNow() { app.scope.launch { app.repo.sync() } }
}
