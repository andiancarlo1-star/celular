package com.chargelink.app

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import com.chargelink.app.ui.navigation.ChargeLinkApp
import com.chargelink.app.ui.navigation.NavigationRequests
import com.chargelink.app.ui.theme.ChargeLinkTheme
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking

class MainActivity : ComponentActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        val app = application as ChargeLinkApplication
        val onboardingCompleted = runBlocking {
            app.container.settingsRepository.settings.first().onboardingCompleted
        }
        handleIntent(intent)

        setContent {
            ChargeLinkTheme {
                ChargeLinkApp(initialOnboardingCompleted = onboardingCompleted)
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        handleIntent(intent)
    }

    private fun handleIntent(intent: Intent?) {
        if (intent?.getBooleanExtra(EXTRA_OPEN_SETTINGS, false) == true) {
            NavigationRequests.openSettings.value = true
            intent.removeExtra(EXTRA_OPEN_SETTINGS)
        }
    }

    companion object {
        const val EXTRA_OPEN_SETTINGS = "com.chargelink.app.OPEN_SETTINGS"
    }
}
