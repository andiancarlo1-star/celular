package com.chargelink.app.ui.xiaomi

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
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.Power
import androidx.compose.material.icons.rounded.RocketLaunch
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.chargelink.app.util.SystemSettings

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun XiaomiSetupScreen(onBack: () -> Unit) {
    val context = LocalContext.current

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Configuración recomendada") },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Volver")
                    }
                }
            )
        }
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .verticalScroll(rememberScrollState())
                .padding(20.dp)
        ) {
            Text(
                text = "Para que ChargeLink pueda avisarte aunque la aplicación esté cerrada, permite que ChargeLink funcione en segundo plano.",
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurface
            )

            Spacer(Modifier.height(20.dp))

            SetupCard(
                icon = Icons.Rounded.NotificationsActive,
                step = "1",
                title = "Permitir notificaciones",
                body = "Asegúrate de que las notificaciones de ChargeLink estén permitidas.",
                actionLabel = "Abrir notificaciones",
                onClick = { context.startActivity(SystemSettings.appNotificationSettingsIntent(context)) }
            )

            Spacer(Modifier.height(12.dp))

            SetupCard(
                icon = Icons.Rounded.Power,
                step = "2",
                title = "Optimización de batería",
                body = "Elige “Sin restricciones” para que el sistema no cierre ChargeLink.",
                actionLabel = "Abrir optimización de batería",
                onClick = { context.startActivity(SystemSettings.batteryOptimizationSettingsIntent()) }
            )

            Spacer(Modifier.height(12.dp))

            SetupCard(
                icon = Icons.Rounded.RocketLaunch,
                step = "3",
                title = "Inicio automático",
                body = "Activa el “Inicio automático” de ChargeLink para que la monitorización se reanude tras reiniciar el teléfono.",
                actionLabel = "Abrir inicio automático",
                onClick = {
                    SystemSettings.autoStartSettingsIntent()?.let {
                        context.startActivity(it)
                    }
                }
            )

            Spacer(Modifier.height(20.dp))

            Text(
                text = "Si algún botón no abre la pantalla esperada, búscala manualmente en:",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(Modifier.height(8.dp))
            Text(
                text = "Ajustes → Aplicaciones → Gestionar aplicaciones → ChargeLink",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurface
            )
            Spacer(Modifier.height(4.dp))
            Text(
                text = "Allí encontrarás: “Inicio automático”, “Ahorro de batería” y “Notificaciones”.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(Modifier.height(24.dp))
        }
    }
}

@Composable
private fun SetupCard(
    icon: ImageVector,
    step: String,
    title: String,
    body: String,
    actionLabel: String,
    onClick: () -> Unit
) {
    androidx.compose.material3.Card(
        modifier = Modifier.fillMaxWidth(),
        colors = androidx.compose.material3.CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surface
        )
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(28.dp)
                )
                Spacer(Modifier.width(12.dp))
                Column {
                    Text(
                        text = "$step. $title",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )
                    Spacer(Modifier.height(4.dp))
                    Text(
                        text = body,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
            Spacer(Modifier.height(12.dp))
            OutlinedButton(
                onClick = onClick,
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(actionLabel)
            }
        }
    }
}
