# ChargeLink - Battery Alerts

Aplicación Android nativa (Kotlin + Jetpack Compose + Material 3) que monitoriza la batería del teléfono y avisa mediante una notificación local cuando la carga alcanza el porcentaje configurado (por defecto 100 %).

Está diseñada para funcionar sin cuenta, sin root y sin backend, pensada para teléfonos **Xiaomi / Redmi / POCO con HyperOS**, pero compatible con cualquier Android 8.0+ (API 26).

---

## 1. Requisitos

| Herramienta | Versión |
|---|---|
| JDK | 17 (Temurin recomendado) |
| Android SDK | compileSdk 35, build-tools 35.0.0 |
| Gradle | 8.9 (incluido en el wrapper) |
| Android Gradle Plugin | 8.7.3 |
| Kotlin | 2.0.21 |
| Teléfono | Android 8.0+ (API 26) |

## 2. Cómo abrir el proyecto

1. Instala **Android Studio** (Ladybug o superior).
2. `File → Open…` y selecciona la carpeta raíz del proyecto (`CHARGELINK`).
3. Espera a que Gradle sincronice (descargará dependencias la primera vez).
4. Asegúrate de tener el SDK de Android instalado (`Settings → Languages & Frameworks → Android SDK`).

> También se puede compilar sin Android Studio, solo con JDK 17 y el Android SDK (ver sección 3).

## 3. Cómo compilar

Con el wrapper de Gradle (no requiere instalar Gradle):

```powershell
# Windows
.\gradlew.bat :app:assembleDebug     # APK de depuración
.\gradlew.bat :app:assembleRelease   # APK de release (firmado, minificado con R8)
.\gradlew.bat :app:bundleRelease     # AAB para futura publicación en Google Play
.\gradlew.bat :app:testDebugUnitTest # Tests unitarios
```

### Configurar el SDK (si compilas por terminal)

Crea un archivo `local.properties` en la raíz con:

```properties
sdk.dir=C\:\\Users\\TU_USUARIO\\AppData\\Local\\Android\\Sdk
```

## 4. Cómo generar el APK

Los APK ya generados están en la carpeta `dist/`:

| Archivo | Descripción |
|---|---|
| `dist/ChargeLink-release.apk` | APK de producción, firmado, 1.3 MB aprox. |
| `dist/ChargeLink-debug.apk` | APK de depuración (16 MB) |
| `dist/ChargeLink-release.aab` | Bundle para Play Store |

Para regenerarlos:

```powershell
.\gradlew.bat :app:assembleDebug
.\gradlew.bat :app:assembleRelease
```

Salida:

- `app/build/outputs/apk/release/app-release.apk`
- `app/build/outputs/apk/debug/app-debug.apk`
- `app/build/outputs/bundle/release/app-release.aab`

### Firma del Release

- El proyecto lee `keystore.properties` (raíz). **Este archivo NO se sube al repositorio** (está en `.gitignore`).
- El keystore se genera con `keytool` y se guarda en `signing/` (también ignorado).
- Si no existe `keystore.properties`, el release se firma con la clave de depuración para que el proyecto compile en cualquier máquina.
- **Guarda `signing/chargelink-release.keystore` y sus contraseñas**: si lo pierdes, no podrás actualizar la app en el futuro conservando la identidad de firma.

## 5. Cómo instalar el APK en el teléfono

1. Copia `ChargeLink-release.apk` al teléfono (USB, Google Drive, WhatsApp…).
2. Ábrelo desde el explorador de archivos.
3. Si aparece "Instalar aplicaciones desconocidas", permite el origen (normalmente tu explorador de archivos o la app desde la que lo abres).
4. Pulsa **Instalar**.

> La primera vez, MIUI/HyperOS mostrará un aviso de "Aplicación desconocida". Es normal: la app no está en Google Play todavía.

## 6. Cómo activar permisos

Al abrir ChargeLink por primera vez:

1. Completa el **onboarding** (4 pantallas). En la pantalla 2 se solicita el permiso de notificaciones.
2. En la pantalla principal, si ves el aviso **"Permitir uso sin restricciones"**, tócalo y acepta la solicitud de optimización de batería.
3. Verás el indicador verde **"● Monitorización activa"**.

Permisos que usa la aplicación (solo estos):

- `POST_NOTIFICATIONS` – mostrar la alerta de carga.
- `FOREGROUND_SERVICE` + `FOREGROUND_SERVICE_SPECIAL_USE` – notificación persistente de monitorización.
- `RECEIVE_BOOT_COMPLETED` – reanudar la monitorización tras reiniciar.
- `REQUEST_IGNORE_BATTERY_OPTIMIZATIONS` – que el sistema no mate la app.
- `INTERNET` – preparado para el futuro backend (sin uso actual).

## 7. Cómo configurar Xiaomi / HyperOS

Para que la alerta llegue con la app cerrada y la pantalla apagada, activa estos 3 ajustes (la propia app tiene la pantalla **"Configuración recomendada"** con botones que abren cada pantalla):

1. **Notificaciones**: `Ajustes → Aplicaciones → Gestionar aplicaciones → ChargeLink → Notificaciones → Permitir`.
2. **Optimización de batería**: en la app, botón "Permitir uso sin restricciones" → **Sin restricciones**.
3. **Inicio automático**: `Ajustes → Aplicaciones → Gestionar aplicaciones → ChargeLink → Inicio automático → ON`.

Guía detallada paso a paso: [`docs/android-installation.md`](docs/android-installation.md).

## 8. Cómo probar las notificaciones

Sin esperar al 100 %:

1. Abre **Configuración → Probar notificación**.
2. Pulsa **Probar alerta**.
3. Verás la notificación: *"Carga completada / Esta es una notificación de prueba de ChargeLink."*

### Prueba real de la alerta del 100 %

1. En **Configuración → Alertas** deja el porcentaje en 100 %.
2. Conecta el cargador.
3. Cuando la batería llegue a 100 % recibirás *"Carga completada – Tu <dispositivo> ha llegado al 100 %"*.
4. La notificación **solo se envía una vez por ciclo de carga**: si la batería sigue en 100 % no se repite. Al desconectar y volver a conectar, se envía de nuevo (nueva sesión).

## 9. Arquitectura

Separación clara por capas:

```
app/
├── data/
│   ├── local/          # Room: ChargingSessionEntity, DAO, AppDatabase
│   ├── preferences/    # DataStore: SettingsRepositoryImpl
│   ├── remote/         # DTOs y RemoteBatteryRepository (futuro backend)
│   └── repository/     # Implementaciones locales de repositorios
├── domain/
│   ├── model/          # BatteryStatus, ChargingSession, AppSettings, ChargerType
│   ├── repository/     # Interfaces (Battery, Charging, Settings)
│   └── logic/          # Lógica pura y testeable:
│                       #   PercentCalculator, BatteryStatusMapper,
│                       #   ChargingStateMachine (previene duplicados)
├── service/
│   ├── BatteryMonitorHandler.kt   # Orquesta la monitorización (estado + DB + alertas)
│   └── BatteryMonitorService.kt   # Servicio en primer plano (specialUse)
├── receiver/
│   ├── BatteryReceiver.kt         # ACTION_BATTERY_CHANGED (funciona con la app cerrada)
│   └── BootReceiver.kt            # Reinicio / actualización de la app
├── notification/      # NotificationHelper (canales + notificaciones)
├── util/              # DeviceInfo, SystemSettings, TimeFormatter, ChargeLog
└── ui/                # Compose: home, history, settings, onboarding, xiaomi
```

### Funcionamiento de la monitorización

- `BatteryReceiver` (registrado en el manifest) recibe `ACTION_BATTERY_CHANGED` aunque la app esté cerrada.
- `BatteryMonitorHandler` convierte los datos en `BatteryStatus` (con `level / scale * 100`, nunca asumiendo que `EXTRA_LEVEL` es el porcentaje), actualiza la UI y alimenta `ChargingStateMachine`.
- La máquina de estados detecta inicio/fin de sesión y garantiza **una sola notificación por ciclo de carga** (persiste la sesión en Room para sobrevivir a cierres del proceso).
- `BatteryMonitorService` mantiene la notificación persistente "ChargeLink está monitorizando la batería".
- `BootReceiver` reanuda el servicio tras reiniciar (si MIUI lo permite vía Inicio automático).

## 10. Próximos pasos

- [ ] Backend HTTPS (`POST /api/v1/devices/register`, `battery`, `charging/sessions`, `GET history`) con `RemoteBatteryRepository`.
- [ ] Vinculación con la aplicación Windows y notificaciones remotas.
- [ ] Modos FREE / PRO.
- [ ] Historial sincronizado en la nube.
- [ ] Publicación en Google Play (firma con AAB).

---

## Notas de seguridad

- No se registra información personal.
- Los logs verbosos solo se emiten en builds Debug.
- Las claves de firma y contraseñas **no** se suben al repositorio (`.gitignore`).
