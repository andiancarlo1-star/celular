package com.chargelink.app.ui.home

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.HelpOutline
import androidx.compose.material.icons.rounded.BatteryChargingFull
import androidx.compose.material.icons.rounded.BatteryFull
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.Dock
import androidx.compose.material.icons.rounded.ElectricalServices
import androidx.compose.material.icons.rounded.HelpOutline
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.PowerOff
import androidx.compose.material.icons.rounded.Smartphone
import androidx.compose.material.icons.rounded.Usb
import androidx.compose.material.icons.rounded.Thermostat
import androidx.compose.material.icons.rounded.OfflineBolt
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.chargelink.app.ChargeLinkApplication
import com.chargelink.app.R
import com.chargelink.app.domain.model.ChargerType
import com.chargelink.app.domain.model.ChargingState
import com.chargelink.app.pc.PcLinkState
import com.chargelink.app.ui.ChargeLinkViewModelFactory
import com.chargelink.app.ui.components.BatteryGauge
import com.chargelink.app.ui.components.InfoRow
import com.chargelink.app.ui.components.PermissionBanner
import com.chargelink.app.ui.components.StatusDot
import com.chargelink.app.ui.theme.BatteryBlue
import com.chargelink.app.ui.theme.BatteryGreen
import com.chargelink.app.util.SystemSettings
import com.chargelink.app.util.TimeFormatter

@Composable
fun HomeScreen(onOpenXiaomiSetup: () -> Unit) {
    val context = LocalContext.current
    val app = context.applicationContext as ChargeLinkApplication
    val viewModel: HomeViewModel = viewModel(factory = ChargeLinkViewModelFactory(app.container))

    val status by viewModel.batteryStatus.collectAsState()
    val lastUpdate by viewModel.lastUpdate.collectAsState()
    val settings by viewModel.settings.collectAsState()
    val permissions by viewModel.permissions.collectAsState()
    val pcLinkState by viewModel.pcLinkState.collectAsState()
    val chargeEstimateMinutes by viewModel.chargeEstimateMinutes.collectAsState()

    val notificationLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) {
        viewModel.refreshPermissions()
    }

    LaunchedEffect(Unit) {
        viewModel.refreshPermissions()
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    listOf(
                        MaterialTheme.colorScheme.surface,
                        MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
                        MaterialTheme.colorScheme.surface
                    )
                )
            )
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(20.dp)
        ) {
        AppHeader()

        Spacer(Modifier.height(20.dp))

        HeroCard(
            status = status,
            threshold = settings.thresholdPercent,
            estimateMinutes = chargeEstimateMinutes
        )

        Spacer(Modifier.height(16.dp))

        Card(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(24.dp),
            colors = CardDefaults.cardColors(
                containerColor = MaterialTheme.colorScheme.surfaceContainerHigh
            ),
            elevation = CardDefaults.cardElevation(defaultElevation = 0.dp)
        ) {
            Column(modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp)) {
                InfoRow(
                    icon = chargerIcon(status.chargingType),
                    label = context.getString(R.string.label_charger_type),
                    value = status.chargingType.label
                )
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                InfoRow(
                    icon = Icons.Rounded.Smartphone,
                    label = context.getString(R.string.label_device),
                    value = viewModel.deviceName
                )
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                InfoRow(
                    icon = Icons.Rounded.NotificationsActive,
                    label = context.getString(R.string.label_alert_threshold),
                    value = "${settings.thresholdPercent} %"
                )
                status.batteryTemperature?.let { temp ->
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                    InfoRow(
                        icon = Icons.Rounded.Thermostat,
                        label = context.getString(R.string.label_temperature),
                        value = "${"%.1f".format(temp)} °C"
                    )
                }
                status.batteryVoltage?.let { voltage ->
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                    InfoRow(
                        icon = Icons.Rounded.OfflineBolt,
                        label = context.getString(R.string.label_voltage),
                        value = "${voltage} mV"
                    )
                }
            }
        }

        Spacer(Modifier.height(16.dp))

        Row(verticalAlignment = Alignment.CenterVertically) {
            StatusDot(active = settings.monitoringEnabled)
            Spacer(Modifier.width(8.dp))
            Text(
                text = if (settings.monitoringEnabled) {
                    context.getString(R.string.monitoring_active)
                } else {
                    context.getString(R.string.monitoring_inactive)
                },
                style = MaterialTheme.typography.bodyLarge,
                fontWeight = FontWeight.SemiBold,
                color = if (settings.monitoringEnabled) BatteryGreen else Color.Gray
            )
        }

        Spacer(Modifier.height(8.dp))

        Text(
            text = context.getString(
                R.string.last_update,
                lastUpdate?.let { TimeFormatter.formatTime(it) } ?: "--:--"
            ),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )

        if (settings.pcLinkEnabled) {
            Spacer(Modifier.height(8.dp))
            PcStatusRow(state = pcLinkState)
        }

        Spacer(Modifier.height(24.dp))

        if (settings.showNotification && !permissions.notificationsGranted) {
            PermissionBanner(
                title = context.getString(R.string.banner_notifications_required),
                body = context.getString(R.string.banner_notifications_body),
                actionText = context.getString(R.string.action_enable),
                onAction = {
                    notificationLauncher.launch(android.Manifest.permission.POST_NOTIFICATIONS)
                }
            )
            Spacer(Modifier.height(12.dp))
        }

        if (!permissions.batteryOptimizationDisabled) {
            PermissionBanner(
                title = context.getString(R.string.banner_battery_opt),
                body = context.getString(R.string.banner_battery_opt_body),
                actionText = context.getString(R.string.action_configure),
                onAction = {
                    context.startActivity(SystemSettings.requestIgnoreBatteryOptimizationsIntent(context))
                }
            )
            Spacer(Modifier.height(12.dp))
        }

        Spacer(Modifier.height(8.dp))

        OutlinedButton(
            onClick = onOpenXiaomiSetup,
            modifier = Modifier.fillMaxWidth()
        ) {
            Text(context.getString(R.string.settings_xiaomi_setup))
        }

        Spacer(Modifier.height(24.dp))
    }
    }
}

@Composable
private fun AppHeader() {
    val context = LocalContext.current
    Row(verticalAlignment = Alignment.CenterVertically) {
        Box(
            modifier = Modifier
                .size(46.dp)
                .background(
                    brush = Brush.linearGradient(
                        listOf(BatteryBlue, MaterialTheme.colorScheme.primary)
                    ),
                    shape = RoundedCornerShape(14.dp)
                ),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = Icons.Rounded.Bolt,
                contentDescription = null,
                tint = Color.White,
                modifier = Modifier.size(26.dp)
            )
        }
        Spacer(Modifier.width(14.dp))
        Column {
            Text(
                text = context.getString(R.string.app_short_name),
                style = MaterialTheme.typography.titleLarge,
                color = MaterialTheme.colorScheme.onSurface
            )
            Text(
                text = context.getString(R.string.home_header_subtitle),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
private fun HeroCard(
    status: com.chargelink.app.domain.model.BatteryStatus,
    threshold: Int,
    estimateMinutes: Int?
) {
    val context = LocalContext.current
    val heroBrush = when (status.chargingState) {
        ChargingState.DISCONNECTED -> Brush.linearGradient(
            listOf(Color(0xFF4E5A60), Color(0xFF8A959B))
        )
        ChargingState.CHARGING -> Brush.linearGradient(
            listOf(BatteryBlue, BatteryGreen)
        )
        ChargingState.FULL -> Brush.linearGradient(
            listOf(Color(0xFF1B5E20), BatteryGreen)
        )
    }

    val stateIcon = when (status.chargingState) {
        ChargingState.DISCONNECTED -> Icons.Rounded.PowerOff
        ChargingState.CHARGING -> Icons.Rounded.BatteryChargingFull
        ChargingState.FULL -> Icons.Rounded.BatteryFull
    }

    val thresholdProgress = if (threshold > 0) {
        (status.percentage.toFloat() / threshold).coerceIn(0f, 1f)
    } else {
        0f
    }

    val progressLabel = when {
        status.chargingState == ChargingState.DISCONNECTED ->
            context.getString(R.string.home_connect_charger)
        status.percentage >= threshold ->
            context.getString(R.string.home_charge_full)
        else ->
            context.getString(R.string.home_progress_remaining, threshold - status.percentage, threshold)
    }

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .background(heroBrush, shape = RoundedCornerShape(28.dp))
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 24.dp, vertical = 28.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            BatteryGauge(
                percentage = status.percentage,
                isCharging = status.isCharging,
                outlineColor = Color.White.copy(alpha = 0.75f),
                modifier = Modifier.size(170.dp)
            )

            Spacer(Modifier.height(20.dp))

            Text(
                text = "${status.percentage} %",
                style = MaterialTheme.typography.displayLarge,
                color = Color.White,
                fontWeight = FontWeight.Bold
            )

            Spacer(Modifier.height(10.dp))

            Surface(
                color = Color.White.copy(alpha = 0.16f),
                shape = RoundedCornerShape(50)
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = stateIcon,
                        contentDescription = null,
                        tint = Color.White,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(Modifier.width(8.dp))
                    Text(
                        text = status.chargingState.label,
                        style = MaterialTheme.typography.titleMedium,
                        color = Color.White,
                        fontWeight = FontWeight.SemiBold
                    )
                }
            }

            Spacer(Modifier.height(24.dp))

            LinearProgressIndicator(
                progress = { thresholdProgress },
                modifier = Modifier.fillMaxWidth(),
                color = Color.White,
                trackColor = Color.White.copy(alpha = 0.22f),
                strokeCap = androidx.compose.ui.graphics.StrokeCap.Round
            )

            Spacer(Modifier.height(10.dp))

            Text(
                text = progressLabel,
                style = MaterialTheme.typography.bodyMedium,
                color = Color.White.copy(alpha = 0.92f),
                fontWeight = FontWeight.Medium
            )

            if (estimateMinutes != null && status.isCharging && status.percentage < threshold) {
                Spacer(Modifier.height(6.dp))
                Text(
                    text = context.getString(R.string.home_charge_estimate, estimateMinutes, threshold),
                    style = MaterialTheme.typography.bodyMedium,
                    color = Color.White.copy(alpha = 0.92f),
                    fontWeight = FontWeight.Medium
                )
            }
        }
    }
}

private fun chargerIcon(type: ChargerType): ImageVector = when (type) {
    ChargerType.AC -> Icons.Rounded.ElectricalServices
    ChargerType.USB -> Icons.Rounded.Usb
    ChargerType.WIRELESS -> Icons.Rounded.Bolt
    ChargerType.DOCK -> Icons.Rounded.Dock
    ChargerType.UNKNOWN -> Icons.AutoMirrored.Rounded.HelpOutline
}

@Composable
private fun PcStatusRow(state: PcLinkState) {
    val context = LocalContext.current
    val active = state == PcLinkState.CONNECTED
    val warning = state == PcLinkState.SEARCHING
    val error = state == PcLinkState.UNAUTHORIZED
    val label = when (state) {
        PcLinkState.CONNECTED -> context.getString(R.string.pc_status_connected)
        PcLinkState.UNAUTHORIZED -> context.getString(R.string.pc_status_unauthorized)
        PcLinkState.SEARCHING -> context.getString(R.string.pc_status_searching)
        PcLinkState.DISCONNECTED -> context.getString(R.string.pc_status_disconnected)
    }
    val color = when (state) {
        PcLinkState.CONNECTED -> BatteryGreen
        PcLinkState.UNAUTHORIZED -> MaterialTheme.colorScheme.error
        else -> Color.Gray
    }
    Row(verticalAlignment = Alignment.CenterVertically) {
        StatusDot(active = active, warning = warning, error = error)
        Spacer(Modifier.width(8.dp))
        Text(
            text = label,
            style = MaterialTheme.typography.bodyMedium,
            fontWeight = FontWeight.Medium,
            color = color
        )
    }
}
