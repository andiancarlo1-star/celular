package com.chargelink.app.ui.navigation

import kotlinx.coroutines.flow.MutableStateFlow

/**
 * Peticiones de navegación que llegan desde fuera de Compose (por ejemplo, al
 * tocar la notificación de "versión nueva").
 */
object NavigationRequests {
    val openSettings = MutableStateFlow(false)
}
