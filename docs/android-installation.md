# Instalación de ChargeLink en Xiaomi / Redmi / POCO (HyperOS)

Guía paso a paso para instalar y configurar **ChargeLink** en un teléfono Xiaomi con MIUI o HyperOS.

---

## 1. Copiar el APK al teléfono

El archivo a instalar es:

```
dist/ChargeLink-release.apk
```

Opciones para llevarlo al teléfono:

- **Cable USB**: conecta el teléfono y copia el archivo a `Descargas/`.
- **Google Drive / correo**: sube el APK y ábrelo desde el teléfono.
- **WhatsApp / Telegram**: envíalo al teléfono y pulsa sobre el archivo.

## 2. Permitir instalación de aplicaciones desconocidas

En HyperOS, al abrir el APK por primera vez:

1. Abre el archivo desde el explorador de archivos (o desde la app desde la que lo recibiste).
2. Android pedirá **"¿Permitir la instalación de esta aplicación desconocida?"**.
3. Pulsa **Configuración** y activa **Permitir desde esta fuente** (o pulsa *Permitir*).
4. Pulsa **Instalar**.

> Si usas un explorador como *Archivos* de Google, actívalo en:
> `Ajustes → Aplicaciones → Gestionar aplicaciones → Archivos → Instalar aplicaciones desconocidas → Permitir`.

5. Al terminar, pulsa **Listo** y abre **ChargeLink** con **Abrir**.

## 3. Primer inicio (onboarding)

1. Pantalla 1 *"Bienvenido a ChargeLink"* → **Siguiente**.
2. Pantalla 2 *"Activa las notificaciones"* → pulsa **Permitir notificaciones** y confirma.
3. Pantalla 3 *"Permite la ejecución en segundo plano"* → **Siguiente**.
4. Pantalla 4 *"Todo listo"* → **Comenzar**.

## 4. Permisos imprescindibles en HyperOS

Para que la alerta llegue con la **app cerrada** y la **pantalla apagada**, activa 3 ajustes. Todos se pueden abrir desde la app en:

```
Inicio (o Configuración) → "Configuración recomendada"
```

### 4.1 Notificaciones

1. `Ajustes → Aplicaciones → Gestionar aplicaciones → ChargeLink`.
2. Pulsa **Notificaciones**.
3. Activa **Mostrar notificaciones** (si aparece, elige *Todos* o *Sin sonido* según prefieras).

### 4.2 Optimización de batería (crítico)

1. Desde ChargeLink: **Configuración → Sistema → Optimización de batería** (o desde la pantalla recomendada, botón *Abrir optimización de batería*).
2. Busca **ChargeLink**.
3. Elige **Sin restricciones**.

> Sin este paso, HyperOS puede cerrar ChargeLink en segundo plano y la alerta no llegará.

### 4.3 Inicio automático (crítico para después de reiniciar)

1. Desde ChargeLink: botón **Abrir inicio automático** (abre la pantalla de Autostart de MIUI).
2. Localiza **ChargeLink** en la lista.
3. Activa su interruptor.

> Si el botón no funciona en tu versión de HyperOS, hazlo manualmente:
> `Ajustes → Aplicaciones → Gestionar aplicaciones → ChargeLink → Inicio automático → ON`.

## 5. Verificar que todo funciona

1. En la pantalla principal debe aparecer el indicador verde **● Monitorización activa**.
2. En **Configuración → Sistema**:
   - *Estado de notificaciones:* **Permitidas**.
   - *Optimización de batería:* **Desactivada**.
3. Prueba la alerta: **Configuración → Probar notificación → Probar alerta**.
   Debe aparecer la notificación *"Carga completada / Esta es una notificación de prueba de ChargeLink."*

## 6. Prueba real con el cargador

1. Ve a **Configuración → Alertas** y deja el porcentaje en **100 %** (o el que prefieras).
2. Conecta el cargador.
3. La pantalla principal debe cambiar a *Cargando* y mostrar el tipo de cargador (AC/USB/Wireless).
4. Cuando la batería llegue al porcentaje configurado, recibirás la notificación:
   - 100 % → *"🔋 Carga completada – Tu <dispositivo> ha llegado al 100 %."*
   - otro valor → *"⚡ ChargeLink – Tu batería ha alcanzado el 90 %."*
5. **Solo se notifica una vez por ciclo de carga.** Si desconectas y vuelves a conectar, podrás recibirla de nuevo.

## 7. Solución de problemas

| Síntoma | Causa probable | Solución |
|---|---|---|
| No llega la notificación con pantalla apagada | Optimización de batería activa | Poner ChargeLink en **Sin restricciones** (paso 4.2) |
| La app no se reanuda tras reiniciar | Inicio automático desactivado | Activar Autostart (paso 4.3) |
| "Instalación bloqueada" | Instalación de orígenes desconocidos no permitida | Habilitarla en el explorador de archivos (paso 2) |
| "La app se detiene" al instalar | El APK está corrupto o es de otra arquitectura | Descargar de nuevo `ChargeLink-release.apk` |
| La notificación de prueba no aparece | Permiso de notificaciones revocado | Reactivar notificaciones (paso 4.1) y pulsar de nuevo *Probar alerta* |

## 8. Reinstalar o actualizar

- La app guarda el historial y la configuración mientras **no la desinstales**.
- Para actualizar, instala el nuevo APK encima (Android conserva los datos si la firma es la misma).
- Para empezar de cero: `Ajustes → Aplicaciones → Gestionar aplicaciones → ChargeLink → Desinstalar`, y vuelve al paso 1.

---

*ChargeLink respeta las restricciones de Android y de HyperOS: no intenta saltarse permisos ni configuraciones protegidas; solo abre las pantallas del sistema para que tú decidas.*
