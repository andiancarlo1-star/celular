@echo off
rem ============================================================
rem  ChargeLink Desktop - App de escritorio para la PC
rem  Recibe los avisos del telefono por Wi-Fi y muestra el panel.
rem ============================================================
cd /d "%~dp0"

rem Lanzar la app compilada (no necesita Python) o el codigo fuente
if exist "ChargeLinkDesktop.exe" (
    start "" "ChargeLinkDesktop.exe"
) else (
    py -m pip install -r requirements.txt >nul 2>&1
    python chargelink_desktop.py
)

echo ChargeLink Desktop iniciado. Si ya habia una ventana abierta,
echo esta copia se cierra sola (solo se permite una instancia).
timeout /t 4 >nul