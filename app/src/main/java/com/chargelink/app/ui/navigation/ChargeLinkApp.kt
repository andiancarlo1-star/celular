package com.chargelink.app.ui.navigation

import android.content.Context
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.BatteryChargingFull
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLifecycleOwner
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavDestination.Companion.hierarchy
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.NavHostController
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.chargelink.app.ChargeLinkApplication
import com.chargelink.app.R
import com.chargelink.app.domain.model.AppSettings
import com.chargelink.app.service.BatteryMonitorService
import com.chargelink.app.ui.ChargeLinkViewModelFactory
import com.chargelink.app.ui.history.HistoryScreen
import com.chargelink.app.ui.home.HomeScreen
import com.chargelink.app.ui.onboarding.OnboardingScreen
import com.chargelink.app.ui.settings.SettingsScreen
import com.chargelink.app.ui.xiaomi.XiaomiSetupScreen
import kotlinx.coroutines.launch

private object Routes {
    const val ONBOARDING = "onboarding"
    const val HOME = "home"
    const val HISTORY = "history"
    const val SETTINGS = "settings"
    const val XIAOMI = "xiaomi_setup"
}

@Composable
fun ChargeLinkApp(initialOnboardingCompleted: Boolean) {
    val app = LocalContext.current.applicationContext as ChargeLinkApplication
    val container = app.container

    val settings by container.settingsRepository.settings.collectAsState(initial = AppSettings())

    LaunchedEffect(settings) {
        container.monitor.onSettingsChanged(settings)
    }

    LaunchedEffect(Unit) {
        if (settings.monitoringEnabled) {
            BatteryMonitorService.start(app)
        }
    }

    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                container.monitor.refresh(app)
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    var onboardingDone by remember { mutableStateOf(initialOnboardingCompleted) }

    val navController = rememberNavController()
    val backStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = backStackEntry?.destination?.route

    LaunchedEffect(onboardingDone) {
        if (onboardingDone && navController.currentDestination?.route == Routes.ONBOARDING) {
            navController.navigate(Routes.HOME) {
                popUpTo(Routes.ONBOARDING) { inclusive = true }
            }
        }
    }

    val openSettingsRequest by NavigationRequests.openSettings.collectAsState()
    LaunchedEffect(openSettingsRequest, onboardingDone) {
        if (openSettingsRequest && onboardingDone) {
            NavigationRequests.openSettings.value = false
            navController.navigate(Routes.SETTINGS) {
                popUpTo(navController.graph.findStartDestination().id) { saveState = true }
                launchSingleTop = true
                restoreState = true
            }
        }
    }

    val bottomBarScreens = setOf(Routes.HOME, Routes.HISTORY, Routes.SETTINGS)

    Scaffold(
        bottomBar = {
            if (currentRoute in bottomBarScreens) {
                ChargeLinkBottomBar(
                    currentRoute = currentRoute,
                    onNavigate = { route ->
                        navController.navigate(route) {
                            popUpTo(navController.graph.findStartDestination().id) {
                                saveState = true
                            }
                            launchSingleTop = true
                            restoreState = true
                        }
                    }
                )
            }
        }
    ) { innerPadding ->
        NavHost(
            navController = navController,
            startDestination = if (onboardingDone) Routes.HOME else Routes.ONBOARDING,
            modifier = Modifier.padding(innerPadding)
        ) {
            composable(Routes.ONBOARDING) {
                OnboardingScreen(
                    onFinish = {
                        app.appScope.launch {
                            container.settingsRepository.setOnboardingCompleted(true)
                            container.monitor.onSettingsChanged(settings.copy(onboardingCompleted = true))
                        }
                        onboardingDone = true
                    }
                )
            }
            composable(Routes.HOME) {
                HomeScreen(
                    onOpenXiaomiSetup = { navController.navigate(Routes.XIAOMI) }
                )
            }
            composable(Routes.HISTORY) { HistoryScreen() }
            composable(Routes.SETTINGS) {
                SettingsScreen(
                    onOpenXiaomiSetup = { navController.navigate(Routes.XIAOMI) }
                )
            }
            composable(Routes.XIAOMI) {
                XiaomiSetupScreen(onBack = { navController.popBackStack() })
            }
        }
    }
}

@Composable
private fun ChargeLinkBottomBar(
    currentRoute: String?,
    onNavigate: (String) -> Unit
) {
    val context = LocalContext.current
    val items = listOf(
        BottomBarItem(Routes.HOME, context.getString(R.string.nav_home), Icons.Filled.BatteryChargingFull),
        BottomBarItem(Routes.HISTORY, context.getString(R.string.nav_history), Icons.Filled.History),
        BottomBarItem(Routes.SETTINGS, context.getString(R.string.nav_settings), Icons.Filled.Settings)
    )

    NavigationBar {
        items.forEach { item ->
            NavigationBarItem(
                selected = currentRoute == item.route,
                onClick = { onNavigate(item.route) },
                icon = { Icon(item.icon, contentDescription = item.label) },
                label = { Text(item.label) }
            )
        }
    }
}

private data class BottomBarItem(
    val route: String,
    val label: String,
    val icon: androidx.compose.ui.graphics.vector.ImageVector
)
