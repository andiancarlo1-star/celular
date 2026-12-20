package com.chargelink.app.ui.settings

import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.NotificationsOff
import androidx.compose.material.icons.rounded.Power
import androidx.compose.material.icons.rounded.RocketLaunch
import androidx.compose.material.icons.rounded.Smartphone
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.chargelink.app.ChargeLinkApplication
import com.chargelink.app.R
import com.chargelink.app.domain.logic.VersionComparator
import com.chargelink.app.domain.model.AppSettings
import com.chargelink.app.pc.PcLinkState
import com.chargelink.app.ui.ChargeLinkViewModelFactory
import com.chargelink.app.ui.components.InfoBanner
import com.chargelink.app.ui.components.StatusDot
import com.chargelink.app.ui.theme.BatteryGreen
import com.chargelink.app.util.SystemSettings
import kotlin.math.roundToInt

@Composable
fun SettingsScreen(onOpenXiaomiSetup: () -> Unit) {
    val context = LocalContext.current
    val app = context.applicationContext as ChargeLinkApplication
    val viewModel: SettingsViewModel = viewModel(factory = ChargeLinkViewModelFactory(app.container))

    val settings by viewModel.settings.collectAsState()
    val systemInfo by viewModel.systemInfo.collectAsState()
    val pcLinkState by viewModel.pcLinkState.collectAsState()
    val updateState by viewModel.updateState.collectAsState()
    val pcVersion by viewModel.pcVersion.collectAsState()

    val notificationLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) {
        viewModel.refreshSystemInfo()
    }

    LaunchedEffect(Unit) {
        viewModel.refreshSystemInfo()
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(20.dp)
    ) {
        Text(
            text = context.getString(R.string.settings_title),
            style = MaterialTheme.typography.titleLarge
        )
        Spacer(Modifier.height(16.dp))

        SectionCard(title = context.getString(R.string.settings_section_alerts)) {
            SwitchRow(
                label = context.getString(R.string.settings_alerts_enabled),
                checked = settings.alertsEnabled,
                onCheckedChange = viewModel::setAlertsEnabled
            )
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
            SwitchRow(
                label = context.getString(R.string.settings_progress_enabled),
                sublabel = context.getString(R.string.settings_progress_enabled_body),
                checked = settings.progressNotificationsEnabled,
                enabled = settings.alertsEnabled,
                onCheckedChange = viewModel::setProgressNotificationsEnabled
            )
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
            ThresholdPicker(
                value = settings.thresholdPercent,
                enabled = settings.alertsEnabled,
                onChange = viewModel::setThresholdPercent
            )
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
            SwitchRow(
                label = context.getString(R.string.settings_low_battery),
                sublabel = context.getString(R.string.settings_low_battery_body),
                checked = settings.lowBatteryEnabled,
                enabled = settings.alertsEnabled,
                onCheckedChange = viewModel::setLowBatteryEnabled
            )
            if (settings.lowBatteryEnabled) {
                LowBatteryPicker(
                    value = settings.lowBatteryPercent,
                    enabled = settings.alertsEnabled,
                    onChange = viewModel::setLowBatteryPercent
                )
            }
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
            SwitchRow(
                label = context.getString(R.string.settings_sound),
                checked = settings.soundEnabled,
                enabled = settings.alertsEnabled,
                onCheckedChange = viewModel::setSoundEnabled
            )
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
            SwitchRow(
                label = context.getString(R.string.settings_vibration),
                checked = settings.vibrationEnabled,
                enabled = settings.alertsEnabled,
                onCheckedChange = viewModel::setVibrationEnabled
            )
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
            SwitchRow(
                label = context.getString(R.string.settings_show_notification),
                checked = settings.showNotification,
                enabled = settings.alertsEnabled,
                onCheckedChange = viewModel::setShowNotification
            )
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
            SwitchRow(
                label = context.getString(R.string.settings_quiet_hours),
                sublabel = context.getString(
                    R.string.settings_quiet_hours_body,
                    formatMinute(settings.quietStartMinute),
                    formatMinute(settings.quietEndMinute)
                ),
                checked = settings.quietHoursEnabled,
                enabled = settings.alertsEnabled,
                onCheckedChange = viewModel::setQuietHoursEnabled
            )
            if (settings.quietHoursEnabled) {
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                QuietTimeRow(
                    label = context.getString(R.string.settings_quiet_start),
                    value = formatMinute(settings.quietStartMinute),
                    enabled = settings.alertsEnabled,
                    onClick = {
                        showTimePicker(
                            context = context,
                            initialMinute = settings.quietStartMinute,
                            onResult = viewModel::setQuietStartMinute
                        )
                    }
                )
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                QuietTimeRow(
                    label = context.getString(R.string.settings_quiet_end),
                    value = formatMinute(settings.quietEndMinute),
                    enabled = settings.alertsEnabled,
                    onClick = {
                        showTimePicker(
                            context = context,
                            initialMinute = settings.quietEndMinute,
                            onResult = viewModel::setQuietEndMinute
                        )
                    }
                )
            }
        }

        Spacer(Modifier.height(16.dp))

        SectionCard(title = context.getString(R.string.settings_section_monitoring)) {
            SwitchRow(
                label = context.getString(R.string.settings_monitoring_enabled),
                sublabel = context.getString(R.string.settings_monitoring_body),
                checked = settings.monitoringEnabled,
                onCheckedChange = viewModel::setMonitoringEnabled
            )
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
            SwitchRow(
                label = context.getString(R.string.settings_autostop_enabled),
                sublabel = context.getString(R.string.settings_autostop_body),
                checked = settings.autoStopEnabled,
                onCheckedChange = viewModel::setAutoStopEnabled
            )
        }

        Spacer(Modifier.height(16.dp))

        SectionCard(title = context.getString(R.string.settings_section_pc)) {
            SwitchRow(
                label = context.getString(R.string.settings_pc_enabled),
                sublabel = context.getString(R.string.settings_pc_enabled_body),
                checked = settings.pcLinkEnabled,
                onCheckedChange = viewModel::setPcLinkEnabled
            )
            if (settings.pcLinkEnabled) {
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                PcStatusRow(state = pcLinkState)
                if (pcLinkState == PcLinkState.CONNECTED) {
                    PcVersionRow(phoneVersion = viewModel.versionName, pcVersion = pcVersion)
                }
            }
        }

        Spacer(Modifier.height(16.dp))

        SectionCard(title = context.getString(R.string.settings_section_system)) {
            SystemRow(
                icon = Icons.Rounded.NotificationsActive,
                label = context.getString(R.string.settings_notifications_status),
                value = if (systemInfo.notificationsAllowed) {
                    context.getString(R.string.settings_notifications_allowed)
                } else {
                    context.getString(R.string.settings_notifications_denied)
                },
                valueColor = if (systemInfo.notificationsAllowed) BatteryGreen else MaterialTheme.colorScheme.error,
                onClick = { context.startActivity(SystemSettings.appNotificationSettingsIntent(context)) }
            )
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
            SystemRow(
                icon = Icons.Rounded.Power,
                label = context.getString(R.string.settings_battery_opt_status),
                value = if (systemInfo.batteryOptimizationIgnored) {
                    context.getString(R.string.settings_battery_opt_inactive)
                } else {
                    context.getString(R.string.settings_battery_opt_active)
                },
                valueColor = if (systemInfo.batteryOptimizationIgnored) BatteryGreen else MaterialTheme.colorScheme.error,
                onClick = { context.startActivity(SystemSettings.batteryOptimizationSettingsIntent()) }
            )
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
            SystemRow(
                icon = Icons.Rounded.RocketLaunch,
                label = context.getString(R.string.settings_autostart_status),
                value = if (systemInfo.autoStartAvailable) {
                    context.getString(R.string.settings_autostart_available)
                } else {
                    context.getString(R.string.settings_autostart_unavailable)
                },
                valueColor = MaterialTheme.colorScheme.onSurfaceVariant,
                onClick = {
                    SystemSettings.autoStartSettingsIntent()?.let {
                        context.startActivity(it)
                    }
                }
            )
        }

        Spacer(Modifier.height(16.dp))

        SectionCard(title = null) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(16.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = context.getString(R.string.settings_test_notification),
                        style = MaterialTheme.typography.titleSmall
                    )
                    Spacer(Modifier.height(2.dp))
                    Text(
                        text = context.getString(R.string.settings_test_notification_body),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Spacer(Modifier.width(12.dp))
                OutlinedButton(
                    onClick = {
                        if (systemInfo.notificationPermissionGranted) {
                            viewModel.sendTestNotification()
                        } else {
                            notificationLauncher.launch(android.Manifest.permission.POST_NOTIFICATIONS)
                        }
                    }
                ) {
                    Text(context.getString(R.string.settings_probe))
                }
            }
        }

        Spacer(Modifier.height(16.dp))

        InfoBanner(
            title = context.getString(R.string.settings_xiaomi_setup),
            body = context.getString(R.string.settings_xiaomi_setup_body)
        )
        Spacer(Modifier.height(8.dp))
        OutlinedButton(
            onClick = onOpenXiaomiSetup,
            modifier = Modifier.fillMaxWidth()
        ) {
            Text(context.getString(R.string.settings_xiaomi_setup))
        }

        Spacer(Modifier.height(16.dp))

        SectionCard(title = context.getString(R.string.settings_section_about)) {
            val busy = updateState is UpdateCheckState.Checking ||
                updateState is UpdateCheckState.Downloading
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = context.getString(R.string.settings_about_version, viewModel.versionName),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Spacer(Modifier.height(2.dp))
                    Text(
                        text = updateMessage(context, updateState),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Spacer(Modifier.width(12.dp))
                OutlinedButton(
                    onClick = viewModel::checkForUpdates,
                    enabled = !busy
                ) {
                    Text(context.getString(R.string.settings_check_updates))
                }
            }
            UpdateActions(
                state = updateState,
                onDownload = viewModel::downloadUpdate,
                onInstall = viewModel::installUpdate,
                onOpenPage = { url ->
                    context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)))
                }
            )
        }

        Spacer(Modifier.height(24.dp))
    }
}

@Composable
private fun updateMessage(context: Context, state: UpdateCheckState): String = when (state) {
    UpdateCheckState.Idle -> context.getString(R.string.settings_about_update_hint)
    UpdateCheckState.Checking -> context.getString(R.string.update_state_checking)
    UpdateCheckState.UpToDate -> context.getString(R.string.update_state_uptodate)
    UpdateCheckState.NotConfigured -> context.getString(R.string.update_state_not_configured)
    is UpdateCheckState.Available -> context.getString(
        R.string.update_state_available,
        state.info.latestVersion
    )
    is UpdateCheckState.Downloading -> context.getString(
        R.string.update_state_downloading,
        state.info.latestVersion
    )
    is UpdateCheckState.ReadyToInstall -> context.getString(
        R.string.update_state_ready,
        state.info.latestVersion
    )
    is UpdateCheckState.DownloadFailed -> context.getString(R.string.update_state_download_failed)
    UpdateCheckState.Error -> context.getString(R.string.update_state_error)
}

/**
 * Fila de acciones bajo "Buscar actualizaciones": descargar, progreso,
 * instalar o, si la release no trae APK, abrir la página de la release.
 */
@Composable
private fun UpdateActions(
    state: UpdateCheckState,
    onDownload: () -> Unit,
    onInstall: () -> Unit,
    onOpenPage: (String) -> Unit
) {
    val context = LocalContext.current
    when (state) {
        is UpdateCheckState.Available, is UpdateCheckState.DownloadFailed -> {
            val info = (state as? UpdateCheckState.Available)?.info
                ?: (state as UpdateCheckState.DownloadFailed).info
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
            if (info.notes.isNotBlank()) {
                Text(
                    text = info.notes,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 6,
                    modifier = Modifier.padding(start = 16.dp, end = 16.dp, top = 12.dp)
                )
            }
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 8.dp, vertical = 4.dp),
                horizontalArrangement = Arrangement.End
            ) {
                TextButton(onClick = { onOpenPage(info.pageUrl) }) {
                    Text(context.getString(R.string.update_action_details))
                }
                if (info.apkUrl != null) {
                    Button(onClick = onDownload) {
                        Text(context.getString(R.string.update_action_download))
                    }
                }
            }
        }
        is UpdateCheckState.Downloading -> {
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
            val modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp)
            if (state.progress in 0f..1f) {
                LinearProgressIndicator(progress = { state.progress }, modifier = modifier)
            } else {
                LinearProgressIndicator(modifier = modifier)
            }
        }
        is UpdateCheckState.ReadyToInstall -> {
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = context.getString(R.string.update_install_hint),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.weight(1f)
                )
                Spacer(Modifier.width(12.dp))
                Button(onClick = onInstall) {
                    Text(context.getString(R.string.update_action_install))
                }
            }
        }
        else -> Unit
    }
}

/** Muestra la versión de la PC conectada y avisa si alguna de las dos está desactualizada. */
@Composable
private fun PcVersionRow(phoneVersion: String, pcVersion: String?) {
    val context = LocalContext.current
    val text = when {
        pcVersion == null -> context.getString(R.string.pc_version_unknown)
        VersionComparator.isNewer(phoneVersion, pcVersion) ->
            context.getString(R.string.pc_version_pc_outdated, pcVersion, phoneVersion)
        VersionComparator.isNewer(pcVersion, phoneVersion) ->
            context.getString(R.string.pc_version_phone_outdated, pcVersion)
        else -> context.getString(R.string.pc_version_same, pcVersion)
    }
    val outdated = pcVersion == null || VersionComparator.compare(phoneVersion, pcVersion) != 0
    Text(
        text = text,
        style = MaterialTheme.typography.bodySmall,
        color = if (outdated) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier.padding(start = 16.dp, end = 16.dp, bottom = 12.dp)
    )
}

@Composable
private fun SectionCard(
    title: String?,
    content: @Composable () -> Unit
) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
    ) {
        Column {
            if (title != null) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.primary,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.padding(16.dp)
                )
            }
            content()
        }
    }
}

@Composable
private fun SwitchRow(
    label: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    enabled: Boolean = true,
    sublabel: String? = null
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = label,
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurface
            )
            if (sublabel != null) {
                Spacer(Modifier.height(2.dp))
                Text(
                    text = sublabel,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            enabled = enabled
        )
    }
}

@Composable
private fun ThresholdPicker(
    value: Int,
    enabled: Boolean,
    onChange: (Int) -> Unit
) {
    val context = LocalContext.current
    val quickValues = listOf(80, 85, 90, 95, 100)

    Column(modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                text = context.getString(R.string.settings_threshold, value),
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.weight(1f)
            )
            Text(
                text = "50–100 %",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        Slider(
            value = value.toFloat(),
            onValueChange = { onChange(it.roundToInt().coerceIn(50, 100)) },
            valueRange = 50f..100f,
            steps = 49,
            enabled = enabled
        )
        Row(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            quickValues.forEach { v ->
                FilterChip(
                    selected = value == v,
                    onClick = { onChange(v) },
                    enabled = enabled,
                    label = { Text("$v%") }
                )
            }
        }
    }
}

@Composable
private fun LowBatteryPicker(
    value: Int,
    enabled: Boolean,
    onChange: (Int) -> Unit
) {
    val context = LocalContext.current
    Column(modifier = Modifier.padding(start = 16.dp, end = 16.dp, bottom = 12.dp)) {
        Text(
            text = context.getString(R.string.settings_low_battery_percent, value),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurface
        )
        Spacer(Modifier.height(4.dp))
        Row(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            listOf(10, 15, 20, 25, 30).forEach { v ->
                FilterChip(
                    selected = value == v,
                    onClick = { onChange(v) },
                    enabled = enabled,
                    label = { Text("$v%") }
                )
            }
        }
    }
}

@Composable
private fun SystemRow(
    icon: ImageVector,
    label: String,
    value: String,
    valueColor: Color,
    onClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(16.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.primary,
            modifier = Modifier.size(22.dp)
        )
        Spacer(Modifier.width(12.dp))
        Text(
            text = label,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.weight(1f)
        )
        Text(
            text = value,
            style = MaterialTheme.typography.bodyMedium,
            color = valueColor,
            fontWeight = FontWeight.SemiBold
        )
    }
}

@Composable
private fun QuietTimeRow(
    label: String,
    value: String,
    enabled: Boolean,
    onClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.weight(1f)
        )
        TextButton(onClick = onClick, enabled = enabled) {
            Text(value, fontWeight = FontWeight.SemiBold)
        }
    }
}

private fun showTimePicker(
    context: Context,
    initialMinute: Int,
    onResult: (Int) -> Unit
) {
    android.app.TimePickerDialog(
        context,
        { _, hour, minute -> onResult(hour * 60 + minute) },
        initialMinute / 60,
        initialMinute % 60,
        true
    ).show()
}

private fun formatMinute(minute: Int): String =
    String.format("%02d:%02d", minute / 60, minute % 60)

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
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        StatusDot(active = active, warning = warning, error = error)
        Spacer(Modifier.width(10.dp))
        Text(
            text = label,
            style = MaterialTheme.typography.bodyMedium,
            color = color,
            fontWeight = FontWeight.Medium
        )
    }
}
