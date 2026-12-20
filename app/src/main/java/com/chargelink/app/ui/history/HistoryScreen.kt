package com.chargelink.app.ui.history

import android.content.Context
import androidx.compose.foundation.Canvas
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.chargelink.app.ChargeLinkApplication
import com.chargelink.app.R
import com.chargelink.app.domain.model.ChargingSession
import com.chargelink.app.domain.model.ChargerType
import com.chargelink.app.ui.ChargeLinkViewModelFactory
import com.chargelink.app.ui.components.EmptyState
import com.chargelink.app.ui.theme.BatteryGreen
import com.chargelink.app.util.TimeFormatter

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HistoryScreen() {
    val context = LocalContext.current
    val app = context.applicationContext as ChargeLinkApplication
    val viewModel: HistoryViewModel = viewModel(factory = ChargeLinkViewModelFactory(app.container))
    val sessions by viewModel.sessions.collectAsState()
    val stats by viewModel.stats.collectAsState()

    var sessionToDelete by remember { mutableStateOf<ChargingSession?>(null) }
    var confirmClear by remember { mutableStateOf(false) }

    if (sessions.isEmpty()) {
        EmptyState(
            icon = Icons.Rounded.History,
            title = context.getString(R.string.history_empty_title),
            body = context.getString(R.string.history_empty_body)
        )
        return
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(context.getString(R.string.history_title)) },
                actions = {
                    TextButton(onClick = { confirmClear = true }) {
                        Text(context.getString(R.string.history_clear_all))
                    }
                }
            )
        }
    ) { padding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding),
            contentPadding = androidx.compose.foundation.layout.PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item(key = "summary") {
                HistorySummaryCard(stats = stats, sessions = sessions)
            }
            items(sessions, key = { it.id }) { session ->
                SessionCard(
                    session = session,
                    onDelete = { sessionToDelete = session }
                )
            }
        }
    }

    sessionToDelete?.let { session ->
        AlertDialog(
            onDismissRequest = { sessionToDelete = null },
            title = { Text(context.getString(R.string.history_delete_confirm)) },
            confirmButton = {
                TextButton(onClick = {
                    viewModel.deleteSession(session)
                    sessionToDelete = null
                }) { Text(context.getString(R.string.dialog_delete)) }
            },
            dismissButton = {
                TextButton(onClick = { sessionToDelete = null }) {
                    Text(context.getString(R.string.dialog_cancel))
                }
            }
        )
    }

    if (confirmClear) {
        AlertDialog(
            onDismissRequest = { confirmClear = false },
            title = { Text(context.getString(R.string.history_clear_confirm)) },
            confirmButton = {
                TextButton(onClick = {
                    viewModel.clearHistory()
                    confirmClear = false
                }) { Text(context.getString(R.string.dialog_clear)) }
            },
            dismissButton = {
                TextButton(onClick = { confirmClear = false }) {
                    Text(context.getString(R.string.dialog_cancel))
                }
            }
        )
    }
}

@Composable
private fun SessionCard(
    session: ChargingSession,
    onDelete: () -> Unit
) {
    val context = LocalContext.current
    val chargerLabel = chargerLabel(context, session.chargerType)
    val durationMillis = session.durationMillis

    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surface
        )
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = TimeFormatter.formatDateUpper(session.startTime),
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.weight(1f)
                )
                if (session.thresholdReached) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = Icons.Rounded.Star,
                            contentDescription = null,
                            tint = BatteryGreen,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(Modifier.width(4.dp))
                        Text(
                            text = context.getString(R.string.history_threshold_badge),
                            style = MaterialTheme.typography.labelMedium,
                            color = BatteryGreen,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                }
                IconButton(onClick = onDelete) {
                    Icon(
                        imageVector = Icons.Filled.DeleteOutline,
                        contentDescription = context.getString(R.string.history_delete),
                        tint = MaterialTheme.colorScheme.outline
                    )
                }
            }

            Text(
                text = "${session.startBattery}%  →  ${session.endBattery ?: "–"}%",
                style = MaterialTheme.typography.headlineSmall,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurface
            )

            Spacer(Modifier.height(8.dp))

            Row {
                SessionMeta(icon = Icons.Rounded.Schedule, text = context.getString(
                    R.string.history_duration,
                    if (durationMillis != null) {
                        TimeFormatter.formatDuration(session.startTime, session.startTime + durationMillis)
                    } else {
                        "–"
                    }
                ))
            }
            Spacer(Modifier.height(4.dp))
            Text(
                text = context.getString(R.string.history_charger, chargerLabel),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(Modifier.height(4.dp))
            Text(
                text = context.getString(
                    R.string.history_start_end,
                    TimeFormatter.formatTime(session.startTime),
                    session.endTime?.let { TimeFormatter.formatTime(it) } ?: "–"
                ),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.outline
            )
        }
    }
}

@Composable
private fun SessionMeta(icon: androidx.compose.ui.graphics.vector.ImageVector, text: String) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.primary,
            modifier = Modifier.size(18.dp)
        )
        Spacer(Modifier.width(6.dp))
        Text(
            text = text,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurface
        )
    }
}

@Composable
private fun HistorySummaryCard(stats: HistoryStats, sessions: List<ChargingSession>) {
    val context = LocalContext.current
    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surface
        )
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Text(
                text = context.getString(R.string.history_summary_title),
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.primary,
                fontWeight = FontWeight.Bold
            )
            Spacer(Modifier.height(12.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(28.dp)) {
                StatItem(
                    label = context.getString(R.string.history_stats_sessions),
                    value = stats.totalSessions.toString()
                )
                StatItem(
                    label = context.getString(R.string.history_stats_total),
                    value = formatMinutes(context, stats.totalChargingMinutes)
                )
                StatItem(
                    label = context.getString(R.string.history_stats_avg),
                    value = formatMinutes(context, stats.avgChargingMinutes)
                )
            }
            val completed = sessions.filter { it.durationMillis != null }.takeLast(12)
            if (completed.isNotEmpty()) {
                Spacer(Modifier.height(16.dp))
                SessionChart(sessions = completed)
                Spacer(Modifier.height(6.dp))
                Text(
                    text = context.getString(R.string.history_chart_caption),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

@Composable
private fun StatItem(label: String, value: String) {
    Column {
        Text(
            text = value,
            style = MaterialTheme.typography.headlineSmall,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.onSurface
        )
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

@Composable
private fun SessionChart(sessions: List<ChargingSession>) {
    if (sessions.isEmpty()) return
    val maxMillis = sessions.maxOf { it.durationMillis!! }.coerceAtLeast(1)
    Canvas(
        modifier = Modifier
            .fillMaxWidth()
            .height(120.dp)
    ) {
        val slot = size.width / sessions.size
        val barWidth = slot * 0.55f
        sessions.forEachIndexed { index, session ->
            val h = (session.durationMillis!!.toFloat() / maxMillis) * size.height
            val left = index * slot + (slot - barWidth) / 2f
            drawRoundRect(
                color = BatteryGreen,
                topLeft = Offset(left, size.height - h),
                size = Size(barWidth, h),
                cornerRadius = CornerRadius(6.dp.toPx(), 6.dp.toPx())
            )
        }
    }
}

private fun formatMinutes(context: Context, minutes: Long): String {
    val hours = minutes / 60
    val mins = minutes % 60
    return if (hours > 0) {
        context.getString(R.string.history_duration_short, hours, mins)
    } else {
        context.getString(R.string.history_duration_minutes, mins)
    }
}

private fun chargerLabel(context: Context, type: String): String = runCatching {
    ChargerType.valueOf(type).label
}.getOrElse { context.getString(R.string.charger_unknown) }
