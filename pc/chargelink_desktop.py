#!/usr/bin/env python3
"""
ChargeLink Desktop (PC)
====================================================================
App de escritorio completa que recibe por la red local (WebSocket) el
estado de la bateria del telefono y muestra:

  - Dashboard en tiempo real (porcentaje, estado, dispositivo, tipo de
    cargador, temperatura, voltaje, ultima actualizacion).
  - Historial de sesiones de carga (persistido en sessions.json).
  - Registro de eventos (log) y notificaciones de Windows con sonido.

Requisitos:
  pip install websockets                # obligatorio

Uso:
  python chargelink_desktop.py          # abre la ventana en 0.0.0.0:8765
  python chargelink_desktop.py --port 9000
  python chargelink_desktop.py --no-gui

En el telefono:
  Configuracion > Notificaciones en la PC > activar (la PC se detecta sola
  via broadcast UDP en la misma red Wi-Fi).
"""

import argparse
import asyncio
import base64
import ctypes
import ctypes.wintypes
import hashlib
import json
import logging
import os
import queue
import secrets
import socket
import subprocess
import sys
import threading
import time
import urllib.request
import webbrowser
from xml.sax.saxutils import escape
from datetime import datetime

import websockets

try:
    import tkinter as tk
    from tkinter import ttk, messagebox
    HAS_TK = True
except Exception:  # pragma: no cover
    HAS_TK = False

try:
    import winsound
    HAS_WINSOUND = True
except ImportError:  # pragma: no cover
    HAS_WINSOUND = False

# En modo ventana (--windowed) PyInstaller deja la consola a None; evitamos
# que print() rompa la app redirigiendo a devnull.
if sys.stdout is None:
    sys.stdout = open(os.devnull, "w", encoding="utf-8")
if sys.stderr is None:
    sys.stderr = open(os.devnull, "w", encoding="utf-8")
if sys.stdin is None:
    sys.stdin = open(os.devnull, "r", encoding="utf-8")

BASE_DIR = (
    os.path.dirname(sys.executable)
    if getattr(sys, "frozen", False)
    else os.path.dirname(os.path.abspath(__file__))
)
LOG_PATH = os.path.join(BASE_DIR, "chargelink_pc.log")
SETTINGS_PATH = os.path.join(BASE_DIR, "pc_settings.json")
SESSIONS_PATH = os.path.join(BASE_DIR, "sessions.json")
TOKEN_PATH = os.path.join(BASE_DIR, "bridge_token.txt")

logging.basicConfig(
    level=logging.INFO,
    format="%(asctime)s %(levelname)s %(message)s",
    handlers=[logging.FileHandler(LOG_PATH, encoding="utf-8"), logging.StreamHandler()],
)
LOG = logging.getLogger("chargelink")

# Identidad de la app para las tostadas nativas (icono y nombre en pantalla)
if os.name == "nt":
    try:
        ctypes.windll.shell32.SetCurrentProcessExplicitAppUserModelID("ChargeLink")
    except Exception:  # pragma: no cover
        pass

EVENTS = queue.Queue()

DISCOVERY_PORT = 8766
DISCOVERY_INTERVAL_SECONDS = 3.0

# Version de la app de escritorio. Debe coincidir con versionName de la app
# Android: ambas se publican juntas en la misma release de GitHub.
APP_VERSION = "1.2.0"

# Repositorio de GitHub (owner/repo) donde se publican las releases. Se puede
# sobrescribir con "update_repo" en pc_settings.json. Vacio = sin actualizaciones.
DEFAULT_UPDATE_REPO = "andiancarlo1-star/celular"

UPDATE_CHECK_INTERVAL_SECONDS = 24 * 3600

DEFAULT_SETTINGS = {
    "port": 8765,
    "sound_enabled": True,
    "balloon_enabled": True,
    "autostart": True,
    "auto_update_check": True,
    "update_repo": "",
}

# Paleta oscura (misma linea que la ventana anterior)
BG = "#111419"
CARD = "#1a1f26"
CARD2 = "#222831"
FG = "#e8eaed"
MUTED = "#9aa4af"
GREEN = "#3ddc84"
RED = "#f28b82"
BLUE = "#8ab4f8"
ORANGE = "#fbbc04"


# ---------------------------------------------------------------------------
# Configuracion / persistencia
# ---------------------------------------------------------------------------

def load_settings() -> dict:
    cfg = dict(DEFAULT_SETTINGS)
    try:
        if os.path.exists(SETTINGS_PATH):
            with open(SETTINGS_PATH, "r", encoding="utf-8") as fh:
                data = json.load(fh)
            for k in cfg:
                if k in data:
                    cfg[k] = data[k]
    except Exception as exc:  # pragma: no cover
        LOG.warning("No se pudo leer %s: %s", SETTINGS_PATH, exc)
    return cfg


def save_settings(cfg: dict) -> None:
    try:
        with open(SETTINGS_PATH, "w", encoding="utf-8") as fh:
            json.dump(cfg, fh, ensure_ascii=False, indent=2)
    except Exception as exc:  # pragma: no cover
        LOG.warning("No se pudo guardar %s: %s", SETTINGS_PATH, exc)


def startup_link() -> str:
    appdata = os.environ.get("APPDATA", "")
    return os.path.join(
        appdata, "Microsoft", "Windows", "Start Menu", "Programs",
        "Startup", "ChargeLink.lnk",
    )


def set_autostart(enabled: bool) -> bool:
    """Crea/elimina el acceso directo en el arranque de Windows."""
    try:
        lnk = startup_link()
        if not enabled:
            if os.path.exists(lnk):
                os.remove(lnk)
            return True
        ico = os.path.join(BASE_DIR, "chargelink_icon.ico")
        iconloc = ico if os.path.exists(ico) else os.path.join(BASE_DIR, "ChargeLinkDesktop.exe")
        target = sys.executable
        script = (
            "$w=New-Object -ComObject WScript.Shell;"
            f"$s=$w.CreateShortcut('{lnk.replace(chr(39), chr(39) * 2)}');"
            f"$s.TargetPath='{target.replace(chr(39), chr(39) * 2)}';"
            f"$s.WorkingDirectory='{BASE_DIR.replace(chr(39), chr(39) * 2)}';"
            f"$s.IconLocation='{iconloc.replace(chr(39), chr(39) * 2)}';"
            "$s.Description='ChargeLink';"
            "$s.Save()"
        )
        enc = base64.b64encode(script.encode("utf-16-le")).decode("ascii")
        subprocess.Popen(
            [
                "powershell.exe",
                "-NoProfile",
                "-NonInteractive",
                "-EncodedCommand",
                enc,
            ],
            creationflags=getattr(subprocess, "CREATE_NO_WINDOW", 0),
        )
        return True
    except Exception as exc:  # pragma: no cover
        LOG.warning("Autostart fallo: %s", exc)
        return False


def load_token() -> str:
    if os.path.exists(TOKEN_PATH):
        with open(TOKEN_PATH, "r", encoding="utf-8") as fh:
            token = fh.read().strip()
            if token:
                return token
    token = secrets.token_hex(16)
    with open(TOKEN_PATH, "w", encoding="utf-8") as fh:
        fh.write(token)
    return token


TOKEN = load_token()

MUTEX_HANDLE = None


def acquire_single_instance() -> bool:
    """Evita abrir dos instancias a la vez (causa de 'sin datos' en la ventana)."""
    global MUTEX_HANDLE
    if os.name != "nt":
        return True
    try:
        # use_last_error=True: sin esto ctypes.get_last_error() siempre da 0 y
        # nunca se detecta la otra instancia.
        kernel32 = ctypes.WinDLL("kernel32", use_last_error=True)
        kernel32.CreateMutexW.argtypes = [ctypes.c_void_p, ctypes.c_int, ctypes.c_wchar_p]
        kernel32.CreateMutexW.restype = ctypes.c_void_p
        handle = kernel32.CreateMutexW(None, False, "Local\\ChargeLinkDesktop")
        if not handle:
            return True
        if ctypes.get_last_error() == 183:  # ERROR_ALREADY_EXISTS
            return False
        MUTEX_HANDLE = handle
        return True
    except Exception:  # pragma: no cover
        return True


# ---------------------------------------------------------------------------
# Actualizaciones (GitHub Releases)
# ---------------------------------------------------------------------------

def version_tuple(version: str) -> tuple:
    """'v1.2.3-beta' -> (1, 2, 3). Segmentos no numericos cuentan como 0."""
    core = (version or "").strip().lstrip("vV").split("-")[0].split("+")[0]
    parts = []
    for seg in core.split("."):
        digits = ""
        for ch in seg:
            if not ch.isdigit():
                break
            digits += ch
        parts.append(int(digits) if digits else 0)
    while len(parts) > 1 and parts[-1] == 0:
        parts.pop()
    return tuple(parts)


def is_newer(candidate: str, current: str) -> bool:
    return version_tuple(candidate) > version_tuple(current)


def update_repo(cfg: dict) -> str:
    repo = (cfg.get("update_repo") or DEFAULT_UPDATE_REPO or "").strip()
    if repo.count("/") != 1 or any(c.isspace() for c in repo):
        return ""
    return repo


def parse_release(data: dict) -> dict:
    """Extrae de la respuesta de la API de GitHub lo que necesita la PC."""
    info = {
        "version": str(data.get("tag_name", "")).lstrip("vV"),
        "page_url": data.get("html_url") or "",
        "notes": (data.get("body") or "")[:2000],
        "exe_url": None,
        "exe_size": 0,
        "exe_sha256": None,
    }
    for asset in data.get("assets") or []:
        name = str(asset.get("name", ""))
        if name.lower().endswith(".exe"):
            info["exe_url"] = asset.get("browser_download_url")
            info["exe_size"] = int(asset.get("size") or 0)
            digest = str(asset.get("digest") or "")
            if digest.startswith("sha256:"):
                info["exe_sha256"] = digest[len("sha256:"):].lower()
            break
    return info


def fetch_latest_release(repo: str) -> dict:
    url = f"https://api.github.com/repos/{repo}/releases/latest"
    req = urllib.request.Request(
        url,
        headers={"Accept": "application/vnd.github+json", "User-Agent": "ChargeLink-Desktop"},
    )
    with urllib.request.urlopen(req, timeout=15) as resp:
        return parse_release(json.loads(resp.read().decode("utf-8")))


def download_update(info: dict, progress=None) -> str:
    """Descarga el .exe nuevo junto al actual y verifica tamano y SHA-256."""
    if not info.get("exe_url"):
        raise RuntimeError("La release no incluye ChargeLinkDesktop.exe")
    target = os.path.join(BASE_DIR, "ChargeLinkDesktop.update.exe")
    partial = target + ".part"
    req = urllib.request.Request(info["exe_url"], headers={"User-Agent": "ChargeLink-Desktop"})
    sha = hashlib.sha256()
    done = 0
    with urllib.request.urlopen(req, timeout=60) as resp, open(partial, "wb") as out:
        total = int(resp.headers.get("Content-Length") or info.get("exe_size") or 0)
        while True:
            chunk = resp.read(64 * 1024)
            if not chunk:
                break
            out.write(chunk)
            sha.update(chunk)
            done += len(chunk)
            if progress and total:
                progress(done / total)
    expected_size = info.get("exe_size") or 0
    expected_sha = info.get("exe_sha256")
    if (expected_size and done != expected_size) or (expected_sha and sha.hexdigest() != expected_sha):
        os.remove(partial)
        raise RuntimeError("El archivo descargado no coincide con el publicado")
    if os.path.exists(target):
        os.remove(target)
    os.replace(partial, target)
    return target


def write_update_script(new_exe: str, current: str, bat: str, max_tries: int = 60) -> str:
    """Escribe el .bat que reemplaza el .exe y vuelve a abrir la app.

    No espera a un PID concreto: el .exe de PyInstaller (onefile) lo mantiene
    bloqueado el proceso lanzador, que termina despues del proceso de Python.
    En su lugar reintenta el `move` cada ~1 s hasta que el archivo se libera
    (maximo `max_tries` intentos). Si no lo logra, abre la version actual.
    Sin bloques `( )` para no depender de la expansion de %VAR% en cmd.
    """
    lines = [
        "@echo off",
        "set TRIES=0",
        ":retry",
        "ping -n 2 127.0.0.1 >nul",
        f'move /Y "{new_exe}" "{current}" >nul 2>&1',
        "if not errorlevel 1 goto launch",
        "set /a TRIES+=1",
        f"if %TRIES% LSS {max_tries} goto retry",
        ":launch",
        f'start "" "{current}"',
        'del "%~f0"',
    ]
    # cmd.exe lee los .bat en la pagina de codigos OEM (rutas con tildes).
    # newline="\r\n" convierte cada "\n" en CRLF una sola vez.
    with open(
        bat, "w", encoding="oem" if os.name == "nt" else "utf-8",
        errors="replace", newline="\r\n",
    ) as fh:
        fh.write("\n".join(lines) + "\n")
    return bat


def clean_child_env() -> dict:
    """Entorno para lanzar una instancia NUEVA e independiente del .exe.

    El .exe de PyInstaller deja en el entorno variables (_PYI_*, TCL_LIBRARY,
    ...) que apuntan a su carpeta temporal _MEI. Si la copia nueva las hereda,
    cree ser un proceso hijo de la vieja y busca python3XX.dll en esa carpeta,
    que ya se borro: "Failed to load Python DLL". Se quitan esas variables y se
    pide al cargador que reinicie su entorno.
    """
    mei = getattr(sys, "_MEIPASS", None)
    env = {
        k: v for k, v in os.environ.items()
        if not k.upper().startswith("_PYI") and k.upper() != "_MEIPASS2"
        and not (mei and mei.lower() in v.lower())
    }
    env["PYINSTALLER_RESET_ENVIRONMENT"] = "1"
    return env


def apply_update(new_exe: str) -> None:
    """Lanza el .bat de reemplazo. El llamador debe cerrar la app justo despues."""
    bat = write_update_script(
        new_exe, sys.executable, os.path.join(BASE_DIR, "chargelink_update.bat")
    )
    flags = getattr(subprocess, "CREATE_NO_WINDOW", 0) | getattr(
        subprocess, "CREATE_NEW_PROCESS_GROUP", 0
    )
    subprocess.Popen(
        ["cmd.exe", "/c", bat], creationflags=flags, close_fds=True, env=clean_child_env()
    )
    LOG.info("Actualizacion preparada; reiniciando para aplicar %s", new_exe)


def can_self_update() -> bool:
    """Solo el .exe compilado se puede reemplazar a si mismo."""
    return bool(getattr(sys, "frozen", False)) and os.name == "nt"


def check_update_now(cfg: dict) -> None:
    """Consulta la ultima release y publica el resultado en la cola de eventos."""
    repo = update_repo(cfg)
    if not repo:
        EVENTS.put(("update_result", {"status": "not_configured"}))
        return
    try:
        info = fetch_latest_release(repo)
    except Exception as exc:
        LOG.warning("No se pudo comprobar actualizaciones: %s", exc)
        EVENTS.put(("update_result", {"status": "error", "error": str(exc)}))
        return
    if is_newer(info["version"], APP_VERSION):
        EVENTS.put(("update_result", {"status": "available", "info": info}))
    else:
        EVENTS.put(("update_result", {"status": "uptodate", "version": info["version"]}))


def update_loop(cfg: dict, stop: threading.Event) -> None:
    if stop.wait(15):
        return
    while not stop.is_set():
        if cfg.get("auto_update_check", True) and update_repo(cfg):
            check_update_now(cfg)
        if stop.wait(UPDATE_CHECK_INTERVAL_SECONDS):
            return


# ---------------------------------------------------------------------------
# Notificaciones de Windows (toast nativo WinRT)
# ---------------------------------------------------------------------------

def beep() -> None:
    if HAS_WINSOUND:
        try:
            winsound.MessageBeep(winsound.MB_ICONASTERISK)
        except Exception:  # pragma: no cover
            pass


# ---------------------------------------------------------------------------
# Almacen de sesiones (con persistencia en sessions.json)
# ---------------------------------------------------------------------------

class SessionStore:
    def __init__(self):
        self.sessions: list[dict] = []
        self._current: dict | None = None
        self._load()

    def _path(self) -> str:
        return SESSIONS_PATH

    def _load(self) -> None:
        try:
            if os.path.exists(self._path()):
                with open(self._path(), "r", encoding="utf-8") as fh:
                    self.sessions = json.load(fh)
        except Exception as exc:  # pragma: no cover
            LOG.warning("No se pudo leer %s: %s", self._path(), exc)
            self.sessions = []

    def save(self) -> None:
        try:
            with open(self._path(), "w", encoding="utf-8") as fh:
                json.dump(self.sessions[-500:], fh, ensure_ascii=False, indent=2)
        except Exception as exc:  # pragma: no cover
            LOG.warning("No se pudo guardar %s: %s", self._path(), exc)

    def start(self, percent, device, charger="") -> None:
        self._current = {
            "start": datetime.now().isoformat(timespec="seconds"),
            "start_battery": percent,
            "device": device,
            "charger": charger,
            "end": None,
            "end_battery": None,
        }

    def end(self, percent) -> None:
        cur = self._current
        if cur is None:
            return
        cur["end"] = datetime.now().isoformat(timespec="seconds")
        cur["end_battery"] = percent
        self.sessions.append(cur)
        self._current = None
        self.save()


# ---------------------------------------------------------------------------
# Servidor WebSocket + beacon de descubrimiento
# ---------------------------------------------------------------------------

def handle_message(payload: dict, store: SessionStore) -> None:
    kind = payload.get("type")
    percent = payload.get("percent")
    device = payload.get("device") or "Tu dispositivo"
    state = payload.get("state")
    charging = payload.get("charging")
    charger = payload.get("charger") or ""
    temperature = payload.get("temperature")
    voltage = payload.get("voltage")

    if kind == "status":
        EVENTS.put(("status", payload))
        return

    if kind == "session_start":
        store.start(percent, device, charger)
        EVENTS.put(("session", None))
        EVENTS.put(("data", {"text": f"Telefono conecto el cargador al {percent}%"}))

    elif kind == "session_end":
        store.end(percent)
        EVENTS.put(("session", None))
        EVENTS.put(("data", {"text": f"Cargador desconectado al {percent}%"}))

    elif kind == "cut_power":
        EVENTS.put(("cut_power", payload))

    elif kind == "full":
        EVENTS.put(("full", percent))
    elif kind == "threshold":
        EVENTS.put(("threshold", percent))
    elif kind == "progress":
        EVENTS.put(("progress", percent))
    elif kind == "battery_low":
        EVENTS.put(("battery_low", {"percent": percent, "critical": bool(payload.get("critical"))}))

    else:
        EVENTS.put(("data", {"text": f"Mensaje: {kind} ({payload})"}))


async def handle_client(websocket, store: SessionStore) -> None:
    peer = getattr(websocket, "remote_address", None)
    authed = False
    try:
        async for raw in websocket:
            try:
                payload = json.loads(raw)
            except (json.JSONDecodeError, TypeError):
                continue
            kind = payload.get("type")
            if not authed:
                if kind == "auth" and payload.get("token") == TOKEN:
                    authed = True
                    phone_version = str(payload.get("app_version") or "")
                    LOG.info("Telefono autenticado: %s (app %s)", peer, phone_version or "?")
                    EVENTS.put(("connected", peer))
                    EVENTS.put(("phone_version", phone_version))
                    await websocket.send(
                        json.dumps({"type": "auth_ok", "pc_version": APP_VERSION})
                    )
                else:
                    LOG.warning("Autenticacion fallida desde %s", peer)
                    EVENTS.put(("unauthorized", peer))
                    await websocket.close(code=1008, reason="token invalido")
                    return
            elif kind == "ping":
                await websocket.send(json.dumps({"type": "pong", "time": int(time.time())}))
            else:
                handle_message(payload, store)
    except Exception as exc:  # conexiones normales
        LOG.debug("Cliente terminado (%s): %s", peer, exc)
    finally:
        if authed:
            LOG.info("Telefono desconectado: %s", peer)
            EVENTS.put(("disconnected", None))


async def serve(host: str, port: int, store: SessionStore) -> None:
    async with websockets.serve(
        lambda ws: handle_client(ws, store), host, port
    ):
        LOG.info("Servidor WebSocket activo en %s:%s", host, port)
        await asyncio.Future()


def run_server(host: str, port: int, store: SessionStore) -> None:
    try:
        asyncio.run(serve(host, port, store))
    except (KeyboardInterrupt, SystemExit):
        pass
    except Exception as exc:  # p. ej. puerto en uso
        LOG.exception("Servidor fallo: %s", exc)
        EVENTS.put(("server_error", str(exc)))


def _toast_windows(title: str, message: str, percent: int = None) -> None:
    """Notificacion nativa de Windows (WinRT) estilo WhatsApp: avatar circular
    con el icono de la app + titulo + mensaje."""
    try:
        icon_name = (
            "chargelink_icon.png"
            if percent is not None and percent >= 100
            else "chargelink_icon_blue.png"
        )
        payload = base64.b64encode(
            json.dumps(
                {
                    "t": escape(title),
                    "b": escape(message),
                    "h": "file:///"
                    + os.path.join(BASE_DIR, icon_name).replace("\\", "/"),
                }
            ).encode("utf-8")
        ).decode("ascii")
        ps = (
            "$d=[System.Text.Encoding]::UTF8.GetString([Convert]::FromBase64String('"
            + payload
            + "'))|ConvertFrom-Json;"
            "[Windows.UI.Notifications.ToastNotificationManager,Windows.UI.Notifications,ContentType=WindowsRuntime]|Out-Null;"
            "[Windows.Data.Xml.Dom.XmlDocument,Windows.Data.Xml.Dom.XmlDocument,ContentType=WindowsRuntime]|Out-Null;"
            "$x=[Windows.Data.Xml.Dom.XmlDocument]::new();"
            "$x.LoadXml('<toast><visual><binding template=\"ToastGeneric\">"
            "<image placement=\"appLogoOverride\" hint-crop=\"circle\" src=\"' + $d.h + '\"/>"
            "<text>' + $d.t + '</text><text>' + $d.b + '</text>"
            "</binding></visual></toast>');"
            "$n=[Windows.UI.Notifications.ToastNotificationManager]::CreateToastNotifier('ChargeLink');"
            "$n.Show([Windows.UI.Notifications.ToastNotification]::new($x))"
        )
        subprocess.Popen(
            [
                "powershell.exe",
                "-NoProfile",
                "-NonInteractive",
                "-WindowStyle",
                "Hidden",
                "-Command",
                ps,
            ],
            creationflags=getattr(subprocess, "CREATE_NO_WINDOW", 0),
        )
    except Exception as exc:  # pragma: no cover
        LOG.warning("Toast PowerShell fallo: %s", exc)


def local_ips() -> list:
    ips = set()

    def usable(ip: str) -> bool:
        return bool(ip) and not ip.startswith(("127.", "169.254."))

    try:
        for info in socket.getaddrinfo(socket.gethostname(), None):
            if info[0] == socket.AF_INET and usable(info[4][0]):
                ips.add(info[4][0])
    except OSError:
        pass

    # IP de la interfaz con ruta por defecto (la que comparte LAN con el telefono)
    try:
        s = socket.socket(socket.AF_INET, socket.SOCK_DGRAM)
        try:
            s.connect(("8.8.8.8", 80))
            if usable(s.getsockname()[0]):
                ips.add(s.getsockname()[0])
        finally:
            s.close()
    except OSError:
        pass

    return sorted(ips)


def _broadcast_target(ip: str) -> str:
    head, _, _ = ip.rpartition(".")
    return f"{head}.255" if head else "255.255.255.255"


def beacon_loop(port: int, stop: threading.Event) -> None:
    sock = socket.socket(socket.AF_INET, socket.SOCK_DGRAM)
    sock.setsockopt(socket.SOL_SOCKET, socket.SO_BROADCAST, 1)
    try:
        while not stop.is_set():
            for ip in local_ips():
                if ip.startswith("127."):
                    continue
                payload = json.dumps(
                    {"app": "chargelink", "ip": ip, "port": port, "token": TOKEN}
                ).encode()
                for target in {"255.255.255.255", _broadcast_target(ip)}:
                    try:
                        sock.sendto(payload, (target, DISCOVERY_PORT))
                    except OSError:
                        pass
            stop.wait(DISCOVERY_INTERVAL_SECONDS)
    except Exception:  # pragma: no cover
        pass
    finally:
        try:
            sock.close()
        except OSError:
            pass


# ---------------------------------------------------------------------------
# Ventana de escritorio (Tkinter)
# ---------------------------------------------------------------------------

class DesktopApp:
    def __init__(self, cfg: dict, store: SessionStore):
        self.cfg = cfg
        self.store = store
        self.connected = False
        self.update_info = None
        self.updating = False
        self.manual_update_check = False

        self.root = tk.Tk()
        self.root.title("ChargeLink - App de escritorio")
        self.root.configure(bg=BG)
        self.root.geometry("960x700")
        self.root.minsize(860, 600)
        self.root.protocol("WM_DELETE_WINDOW", self._on_close)

        self._build_style()
        self._build_ui()
        self._seed_sessions()
        self._poll()

    # ---------------------------- estilos ----------------------------
    def _build_style(self) -> None:
        style = ttk.Style()
        style.theme_use("clam")
        style.configure("CL.TFrame", background=BG)
        style.configure("CL.Card.TFrame", background=CARD)
        style.configure("CL.Card2.TFrame", background=CARD2)
        style.configure("CL.TLabel", background=BG, foreground=FG)
        style.configure("CL.Muted.TLabel", background=BG, foreground=MUTED)
        style.configure("CL.Card.TLabel", background=CARD, foreground=FG)
        style.configure("CL.Card.Muted.TLabel", background=CARD, foreground=MUTED)
        style.configure(
            "CL.Treeview",
            background=CARD2,
            fieldbackground=CARD2,
            foreground=FG,
            bordercolor=CARD2,
            lightcolor=CARD2,
            darkcolor=CARD2,
            rowheight=26,
        )
        style.configure(
            "CL.Treeview.Heading",
            background=CARD,
            foreground=BLUE,
            relief="flat",
        )
        style.map("CL.Treeview", background=[("selected", "#2f3b4d")])
        style.configure(
            "CL.TButton",
            background=BLUE,
            foreground="#0b0e11",
            font=("Segoe UI", 9, "bold"),
            borderwidth=0,
            padding=(10, 6),
        )
        style.map("CL.TButton", background=[("active", "#a7c8fa")])
        style.configure(
            "CL.Red.TButton",
            background=RED,
            foreground="#220000",
            font=("Segoe UI", 9, "bold"),
            borderwidth=0,
            padding=(10, 6),
        )
        style.map("CL.Red.TButton", background=[("active", "#fbb5af")])
        style.configure(
            "CL.Horizontal.TCheckbutton",
            background=BG,
            foreground=FG,
        )
        style.map("CL.Horizontal.TCheckbutton", background=[("active", BG)])
        style.configure(
            "CL.Combo",
            background=CARD2,
            foreground=FG,
            fieldbackground=CARD2,
            arrowcolor=MUTED,
        )

    # ---------------------------- construccion ----------------------------
    def _build_ui(self) -> None:
        root = self.root

        header = tk.Frame(root, bg=BG)
        header.pack(fill="x", padx=20, pady=(16, 10))

        brand = tk.Frame(header, bg=BG)
        brand.pack(side="left")
        brand_img = os.path.join(BASE_DIR, "chargelink_icon.png")
        if os.path.exists(brand_img):
            try:
                self.brand_img = tk.PhotoImage(file=brand_img)
                self.brand_img = self.brand_img.subsample(5, 5)
                tk.Label(brand, image=self.brand_img, bg=BG).pack(side="left", padx=(0, 10))
            except Exception:  # pragma: no cover
                pass
        tk.Label(brand, text="ChargeLink", bg=BG, fg=BLUE, font=("Segoe UI", 22, "bold")).pack(side="left")

        header_right = tk.Frame(header, bg=BG)
        header_right.pack(side="right")

        pill = tk.Frame(header_right, bg=CARD)
        pill.pack(side="top", anchor="e", pady=(0, 4))
        self.status_dot = tk.Label(pill, text=" ", bg=RED, width=2, height=1)
        self.status_dot.pack(side="left", padx=(12, 8), pady=5)
        self.status_text = tk.Label(pill, text="Esperando telefono...", bg=CARD, fg=MUTED, font=("Segoe UI", 10, "bold"))
        self.status_text.pack(side="left", padx=(0, 14))

        self.ips_label = tk.Label(header_right, text="", bg=BG, fg=MUTED, font=("Segoe UI", 9))
        self.ips_label.pack(side="top", anchor="e")

        # Boton de actualizacion: solo visible cuando hay una version nueva.
        self.update_btn = ttk.Button(header_right, text="", style="CL.TButton", command=self._start_update)

        # --- Columna izquierda: estado en vivo -----------------------
        left = tk.Frame(root, bg=BG)
        left.pack(side="left", fill="both", expand=True, padx=(18, 8), pady=(6, 18))

        card = tk.Frame(left, bg=CARD)
        card.pack(fill="x")

        self.percent_label = tk.Label(card, text="--%", bg=CARD, fg=MUTED, font=("Segoe UI", 54, "bold"))
        self.percent_label.pack(pady=(16, 4))

        self.device_label = tk.Label(card, text="Sin datos del dispositivo", bg=CARD, fg=FG, font=("Segoe UI", 13, "bold"))
        self.device_label.pack()

        self.state_label = tk.Label(card, text="--", bg=CARD, fg=MUTED, font=("Segoe UI", 11))
        self.state_label.pack(pady=(2, 6))

        details = tk.Frame(card, bg=CARD)
        details.pack(pady=(0, 16))
        self.detail_charging = self._detail(details, "Corriente", "Esperando", 0)
        self.detail_charger = self._detail(details, "Cargador", "--", 1)
        self.detail_temp = self._detail(details, "Temperatura", "--", 2)
        self.detail_voltage = self._detail(details, "Voltaje", "--", 3)
        self.last_update_label = tk.Label(card, text="Ultima actualizacion: --:--:--", bg=CARD, fg=MUTED, font=("Segoe UI", 9))
        self.last_update_label.pack(pady=(0, 14))

        # Seccion de corte de corriente
        # --- General: opciones de la app ----------------------------
        gen = tk.Frame(left, bg=CARD2)
        gen.pack(fill="x", pady=(14, 0))
        tk.Label(gen, text="General", bg=CARD2, fg=BLUE, font=("Segoe UI", 10, "bold")).pack(anchor="w", padx=14, pady=(10, 2))
        self.autostart_var = tk.BooleanVar(value=bool(self.cfg.get("autostart", True)))
        ttk.Checkbutton(
            gen, text="Iniciar con Windows", variable=self.autostart_var,
            style="CL.Horizontal.TCheckbutton", command=self._toggle_autostart,
        ).pack(anchor="w", padx=14)
        self.sound_var = tk.BooleanVar(value=bool(self.cfg.get("sound_enabled", True)))
        ttk.Checkbutton(
            gen, text="Sonido al cargar / completar", variable=self.sound_var,
            style="CL.Horizontal.TCheckbutton", command=self._toggle_sound,
        ).pack(anchor="w", padx=14, pady=(2, 0))
        self.balloon_var = tk.BooleanVar(value=bool(self.cfg.get("balloon_enabled", True)))
        ttk.Checkbutton(
            gen, text="Avisos en la PC", variable=self.balloon_var,
            style="CL.Horizontal.TCheckbutton", command=self._toggle_balloon,
        ).pack(anchor="w", padx=14, pady=(2, 0))
        self.auto_update_var = tk.BooleanVar(value=bool(self.cfg.get("auto_update_check", True)))
        ttk.Checkbutton(
            gen, text="Buscar actualizaciones automaticamente", variable=self.auto_update_var,
            style="CL.Horizontal.TCheckbutton", command=self._toggle_auto_update,
        ).pack(anchor="w", padx=14, pady=(2, 0))
        buttons = tk.Frame(gen, bg=CARD2)
        buttons.pack(anchor="w", padx=14, pady=(8, 4))
        ttk.Button(buttons, text="Probar aviso", style="CL.TButton", command=self._probe).pack(side="left")
        self.check_update_btn = ttk.Button(
            buttons, text="Buscar actualizaciones", style="CL.TButton", command=self._check_updates,
        )
        self.check_update_btn.pack(side="left", padx=(8, 0))
        self.version_label = tk.Label(
            gen, text=f"Version {APP_VERSION}", bg=CARD2, fg=MUTED, font=("Segoe UI", 9),
        )
        self.version_label.pack(anchor="w", padx=14, pady=(0, 12))

        # --- Columna derecha: sesiones + log -------------------------
        right = tk.Frame(root, bg=BG)
        right.pack(side="left", fill="both", expand=True, padx=(8, 18), pady=(6, 18))

        tk.Label(right, text="Historial de sesiones", bg=BG, fg=BLUE, font=("Segoe UI", 10, "bold")).pack(anchor="w")
        tree_frame = tk.Frame(right, bg=CARD)
        tree_frame.pack(fill="both", expand=True, pady=(4, 8))
        self.tree = ttk.Treeview(
            tree_frame,
            columns=("start", "end", "from", "to", "charger"),
            show="headings",
            style="CL.Treeview",
        )
        for col, text, width in (
            ("start", "Inicio", 110),
            ("end", "Fin", 110),
            ("from", "Desde", 50),
            ("to", "Hasta", 50),
            ("charger", "Cargador", 70),
        ):
            self.tree.heading(col, text=text)
            self.tree.column(col, width=width, anchor="center")
        vsb = ttk.Scrollbar(tree_frame, orient="vertical", command=self.tree.yview)
        self.tree.configure(yscrollcommand=vsb.set)
        self.tree.pack(side="left", fill="both", expand=True)
        vsb.pack(side="right", fill="y")

        tk.Label(right, text="Registro de eventos", bg=BG, fg=BLUE, font=("Segoe UI", 10, "bold")).pack(anchor="w", pady=(4, 0))
        log_frame = tk.Frame(right, bg=CARD)
        log_frame.pack(fill="both", expand=True, pady=(4, 0))
        self.log_box = tk.Text(
            log_frame, bg=CARD, fg=MUTED, relief="flat", height=8,
            font=("Consolas", 9), state="disabled", padx=8, pady=6,
        )
        log_sb = ttk.Scrollbar(log_frame, orient="vertical", command=self.log_box.yview)
        self.log_box.configure(yscrollcommand=log_sb.set)
        self.log_box.pack(side="left", fill="both", expand=True)
        log_sb.pack(side="right", fill="y")

    def _detail(self, parent, label, value, col) -> tk.Label:
        item = tk.Frame(parent, bg=parent["bg"])
        item.grid(row=0, column=col, padx=10)
        tk.Label(item, text=label, bg=parent["bg"], fg=MUTED, font=("Segoe UI", 8)).pack()
        lbl = tk.Label(item, text=value, bg=parent["bg"], fg=FG, font=("Segoe UI", 10, "bold"))
        lbl.pack()
        return lbl

    def _seed_sessions(self) -> None:
        self._refresh_tree()

    def _refresh_tree(self) -> None:
        self.tree.delete(*self.tree.get_children())
        for s in reversed(self.store.sessions[-50:]):
            def fmt(ts):
                if not ts:
                    return "--"
                try:
                    return datetime.fromisoformat(ts).strftime("%H:%M")
                except ValueError:
                    return ts
            self.tree.insert(
                "",
                "end",
                values=(
                    fmt(s.get("start")),
                    fmt(s.get("end")),
                    f"{s.get('start_battery') or '--'}%",
                    f"{s.get('end_battery') or '--'}%",
                    s.get("charger") or "--",
                ),
            )

    # ---------------------------- eventos ----------------------------
    def _ui_log(self, line: str) -> None:
        self.root.after(
            0, lambda: self._append_log(f"[{datetime.now():%H:%M:%S}] {line}")
        )

    def _toggle_autostart(self) -> None:
        enabled = bool(self.autostart_var.get())
        self.cfg["autostart"] = enabled
        save_settings(self.cfg)
        ok = set_autostart(enabled)
        self._append_log(
            f"[{datetime.now():%H:%M:%S}] Iniciar con Windows: "
            + ("ON" if enabled else "OFF")
            + ("" if ok else " (fallo al crear el acceso directo)")
        )

    def _toggle_auto_update(self) -> None:
        self.cfg["auto_update_check"] = bool(self.auto_update_var.get())
        save_settings(self.cfg)

    # ------------------------- actualizaciones -------------------------
    def _check_updates(self) -> None:
        if not update_repo(self.cfg):
            self.version_label.configure(
                text=f"Version {APP_VERSION} - actualizaciones no configuradas", fg=MUTED
            )
            return
        self.manual_update_check = True
        self.check_update_btn.state(["disabled"])
        self.version_label.configure(text=f"Version {APP_VERSION} - buscando...", fg=MUTED)
        threading.Thread(target=check_update_now, args=(self.cfg,), daemon=True).start()

    def _start_update(self) -> None:
        info = self.update_info
        if not info or self.updating:
            return
        if not can_self_update() or not info.get("exe_url"):
            # Ejecutando desde el .py (o la release no trae .exe): abrir la pagina.
            webbrowser.open(info.get("page_url") or "")
            return
        notes = info.get("notes") or ""
        if not messagebox.askyesno(
            "Actualizar ChargeLink",
            f"Hay una version nueva: {info['version']} (tienes {APP_VERSION}).\n\n"
            + (notes[:600] + "\n\n" if notes else "")
            + "Se descargara y la app se reiniciara sola. ¿Continuar?",
        ):
            return
        self.updating = True
        self.update_btn.state(["disabled"])
        self.update_btn.configure(text="Descargando... 0%")

        def worker():
            try:
                path = download_update(
                    info, progress=lambda p: EVENTS.put(("update_progress", p))
                )
                EVENTS.put(("update_ready", path))
            except Exception as exc:
                LOG.warning("Descarga de actualizacion fallida: %s", exc)
                EVENTS.put(("update_failed", str(exc)))

        threading.Thread(target=worker, daemon=True).start()

    def _handle_update_result(self, result: dict) -> None:
        manual = self.manual_update_check
        self.manual_update_check = False
        self.check_update_btn.state(["!disabled"])
        status = result.get("status")
        if status == "available":
            info = result["info"]
            first_time = not self.update_info or self.update_info.get("version") != info["version"]
            self.update_info = info
            self.version_label.configure(
                text=f"Version {APP_VERSION} - nueva version {info['version']} disponible", fg=ORANGE
            )
            self.update_btn.configure(text=f"Actualizar a {info['version']}")
            self.update_btn.pack(side="top", anchor="e", pady=(6, 0))
            if first_time:
                self._append_log(f"[{datetime.now():%H:%M:%S}] Nueva version disponible: {info['version']}")
                self._notify(
                    "Actualizacion disponible",
                    f"ChargeLink {info['version']} esta disponible. Abre la app para actualizar.",
                    beep=False,
                )
        elif status == "uptodate":
            self.version_label.configure(text=f"Version {APP_VERSION} - al dia", fg=MUTED)
        elif status == "not_configured":
            self.version_label.configure(
                text=f"Version {APP_VERSION} - actualizaciones no configuradas", fg=MUTED
            )
        elif manual:
            self.version_label.configure(
                text=f"Version {APP_VERSION} - no se pudo comprobar", fg=RED
            )

    def _toggle_sound(self) -> None:
        self.cfg["sound_enabled"] = bool(self.sound_var.get())
        save_settings(self.cfg)

    def _toggle_balloon(self) -> None:
        self.cfg["balloon_enabled"] = bool(self.balloon_var.get())
        save_settings(self.cfg)

    def _append_log(self, line: str) -> None:
        self.log_box.configure(state="normal")
        self.log_box.insert("end", line + "\n")
        self.log_box.see("end")
        self.log_box.configure(state="disabled")

    def _set_state(self, percent, state, charging, color) -> None:
        self.percent_label.configure(text=f"{percent}%", fg=color)
        self.state_label.configure(text=state, fg=color)
        if charging is True:
            self.detail_charging.configure(text="Cargando", fg=GREEN)
        elif charging is False:
            self.detail_charging.configure(text="En bateria", fg=RED)
        else:
            self.detail_charging.configure(text="Esperando", fg=MUTED)

    def _poll(self) -> None:
        try:
            while True:
                kind, value = self.events_get()
                self._dispatch(kind, value)
        except queue.Empty:
            pass
        self.root.after(100, self._poll)

    def events_get(self):
        return EVENTS.get_nowait()

    def _dispatch(self, kind, value) -> None:
        if kind == "connected":
            self.connected = True
            self.status_dot.configure(bg=GREEN)
            self.status_text.configure(text=f"Telefono conectado: {value}", fg=GREEN)
            self._append_log(f"[{datetime.now():%H:%M:%S}] Telefono conectado: {value}")
            self._notify("ChargeLink", "Telefono conectado", beep=False)

        elif kind == "disconnected":
            self.connected = False
            self.status_dot.configure(bg=RED)
            self.status_text.configure(text="Telefono desconectado", fg=RED)
            self._append_log(f"[{datetime.now():%H:%M:%S}] Telefono desconectado")

        elif kind == "unauthorized":
            self.status_dot.configure(bg=RED)
            self.status_text.configure(text="Token incorrecto (revisa bridge_token.txt)", fg=RED)
            self._append_log(f"[{datetime.now():%H:%M:%S}] Intento sin token valido")

        elif kind == "server_error":
            self.status_dot.configure(bg=RED)
            self.status_text.configure(text="Error de servidor (puerto en uso)", fg=RED)
            self._append_log(f"[{datetime.now():%H:%M:%S}] SERVIDOR: {value}")
            try:
                messagebox.showerror(
                    "ChargeLink Desktop",
                    "No se pudo iniciar el servidor.\n\n"
                    + str(value)
                    + "\n\n¿Ya está abierta otra instancia? Ciérrala y vuelve a abrir.",
                )
            except Exception:  # pragma: no cover
                pass

        elif kind == "status":
            payload = value
            percent = payload.get("percent")
            state = payload.get("state") or "Sin datos"
            charging = payload.get("charging")
            device = payload.get("device") or "Tu dispositivo"
            charger = payload.get("charger") or ""
            temperature = payload.get("temperature")
            voltage = payload.get("voltage")

            color = FG
            if charging is True:
                color = GREEN
            elif charging is False:
                color = RED if percent and percent < 20 else FG

            if percent is not None:
                self._set_state(percent, state, charging, color)
                self.device_label.configure(text=device)
                self.detail_charger.configure(text=charger or "--")
                if temperature is not None:
                    self.detail_temp.configure(text=f"{temperature} °C")
                if voltage is not None:
                    self.detail_voltage.configure(text=f"{voltage} V")
                self.last_update_label.configure(
                    text=f"Ultima actualizacion: {datetime.now():%H:%M:%S}"
                )

        elif kind == "cut_power":
            payload = value
            percent = payload.get("percent")
            stopped = payload.get("stopped", False)
            if stopped:
                title = "Corriente cortada"
                msg = f"El telefono pauso la carga al {percent}% (root)"
                self._append_log(f"[{datetime.now():%H:%M:%S}] CORRIENTE CORTADA al {percent}%")
            else:
                title = "Desconecta el cargador"
                msg = f"El telefono llego al {percent}%. Desconecta para cuidar la bateria."
                self._append_log(f"[{datetime.now():%H:%M:%S}] AVISO: desconectar cargador ({percent}%)")
            self._notify(title, msg, beep=True)

        elif kind == "progress":
            self._append_log(f"[{datetime.now():%H:%M:%S}] AVANCE: bateria al {value}%")
            self._notify("Avance de carga", f"Bateria al {value}%", beep=False, percent=value)

        elif kind == "threshold":
            self._append_log(f"[{datetime.now():%H:%M:%S}] UMBRAL: bateria al {value}%")
            self._notify("Umbral alcanzado", f"Tu dispositivo llego al {value}%", beep=True, percent=value)

        elif kind == "full":
            self._append_log(f"[{datetime.now():%H:%M:%S}] CARGA COMPLETA al {value}%")
            self._notify(
                "Carga completada",
                "Tu dispositivo llego al 100%. Puedes desconectar el cargador.",
                beep=True,
                percent=100,
            )

        elif kind == "battery_low":
            percent = value.get("percent")
            critical = value.get("critical", False)
            label = "BATERIA MUY BAJA" if critical else "BATERIA BAJA"
            self._append_log(f"[{datetime.now():%H:%M:%S}] {label}: {percent}%")
            self._notify(
                "Bateria muy baja" if critical else "Bateria baja",
                f"Tu telefono esta al {percent}%. Conecta el cargador.",
                beep=True,
                percent=percent,
            )

        elif kind == "data":
            text = value.get("text", "")
            self._append_log(f"[{datetime.now():%H:%M:%S}] {text}")

        elif kind == "session":
            self._refresh_tree()

        elif kind == "phone_version":
            phone = value or ""
            if not phone:
                self._append_log(
                    f"[{datetime.now():%H:%M:%S}] La app del celular es antigua: actualizala"
                )
            elif is_newer(phone, APP_VERSION):
                self._append_log(
                    f"[{datetime.now():%H:%M:%S}] El celular tiene ChargeLink {phone}, mas nueva "
                    f"que la PC ({APP_VERSION}): actualiza la app de la PC"
                )
                if update_repo(self.cfg) and not self.update_info:
                    threading.Thread(target=check_update_now, args=(self.cfg,), daemon=True).start()
            elif is_newer(APP_VERSION, phone):
                self._append_log(
                    f"[{datetime.now():%H:%M:%S}] El celular tiene ChargeLink {phone} y la PC "
                    f"{APP_VERSION}: actualiza la app del celular"
                )

        elif kind == "update_result":
            self._handle_update_result(value)

        elif kind == "update_progress":
            self.update_btn.configure(text=f"Descargando... {int(value * 100)}%")

        elif kind == "update_ready":
            self._append_log(f"[{datetime.now():%H:%M:%S}] Actualizacion descargada, reiniciando...")
            try:
                apply_update(value)
            except Exception as exc:
                LOG.warning("No se pudo aplicar la actualizacion: %s", exc)
                self._dispatch("update_failed", str(exc))
                return
            save_settings(self.cfg)
            self.root.destroy()
            os._exit(0)

        elif kind == "update_failed":
            self.updating = False
            self.update_btn.state(["!disabled"])
            if self.update_info:
                self.update_btn.configure(text=f"Actualizar a {self.update_info['version']}")
            self._append_log(f"[{datetime.now():%H:%M:%S}] Fallo la actualizacion: {value}")
            try:
                messagebox.showerror("ChargeLink", f"No se pudo actualizar:\n\n{value}")
            except Exception:  # pragma: no cover
                pass

    # ---------------------------- acciones ----------------------------
    def _notify(self, title: str, message: str, beep: bool, percent: int = None) -> None:
        now = datetime.now().strftime("%H:%M:%S")
        print(f"[{now}] {title} - {message}")
        LOG.info("%s - %s", title, message)
        if beep and self.cfg.get("sound_enabled", True):
            safe_beep()
        if self.cfg.get("balloon_enabled", True):
            _toast_windows(title, message, percent)

    def _probe(self) -> None:
        self._notify("ChargeLink", "Prueba de aviso de la app de escritorio.", beep=True)

    # ---------------------------- cierre ----------------------------
    def _on_close(self) -> None:
        save_settings(self.cfg)
        self.root.destroy()

    def run(self) -> None:
        self.ips_label.configure(
            text="IPs: " + (", ".join(local_ips()) or "(sin IP local)") + f"   Puerto: {self.cfg.get('port', 8765)}"
        )
        self._append_log(f"[{datetime.now():%H:%M:%S}] ChargeLink Desktop iniciado")
        try:
            self.root.mainloop()
        except KeyboardInterrupt:
            self.root.destroy()


def safe_beep() -> None:
    try:
        threading.Thread(target=beep, daemon=True).start()
    except Exception:  # pragma: no cover
        pass


# ---------------------------------------------------------------------------
# Modo sin ventana (consola)
# ---------------------------------------------------------------------------

class ConsoleMode:
    def __init__(self, cfg: dict, store: SessionStore):
        self.cfg = cfg
        self.store = store

    def _poll(self) -> None:
        while True:
            try:
                kind, value = EVENTS.get_nowait()
                self._dispatch(kind, value)
            except queue.Empty:
                time.sleep(0.2)

    def _dispatch(self, kind, value) -> None:
        if kind == "connected":
            print(f"* Telefono conectado: {value}")
        elif kind == "disconnected":
            print("* Telefono desconectado")
        elif kind == "unauthorized":
            print("* Token incorrecto")
        elif kind == "server_error":
            print(f"* Error de servidor: {value}")
        elif kind == "cut_power":
            stopped = value.get("stopped", False)
            print(f"* cut_power: {'corriente cortada' if stopped else 'desconecta el cargador'} (al {value.get('percent')}%)")
        elif kind == "progress":
            print(f"* Avance: bateria al {value}%")
            _toast_windows("Avance de carga", f"Bateria al {value}%", value)
        elif kind == "threshold":
            print(f"* Umbral alcanzado al {value}%")
            _toast_windows("Umbral alcanzado", f"Tu dispositivo llego al {value}%", value)
        elif kind == "full":
            print(f"* CARGA COMPLETA al {value}%")
            _toast_windows(
                "Carga completada",
                "Tu dispositivo llego al 100%. Puedes desconectar el cargador.",
                100,
            )
        elif kind == "data":
            print(f"* {value.get('text')}")
        elif kind == "session":
            pass
        elif kind == "battery_low":
            percent = value.get("percent")
            title = "Bateria muy baja" if value.get("critical") else "Bateria baja"
            print(f"* {title}: {percent}%")
            _toast_windows(title, f"Tu telefono esta al {percent}%. Conecta el cargador.", percent)
        elif kind == "phone_version":
            print(f"* App del celular: {value or 'version antigua'} (PC: {APP_VERSION})")
        elif kind == "update_result" and value.get("status") == "available":
            info = value["info"]
            print(f"* Nueva version {info['version']} disponible: {info['page_url']}")

    def run(self) -> None:
        print("  Esperando conexiones desde el telefono... (Ctrl+C para salir)")
        print(f"  Puerto: {self.cfg.get('port', 8765)}   Token: {TOKEN}")
        try:
            self._poll()
        except KeyboardInterrupt:
            print("\nApp detenida.")


def main() -> None:
    parser = argparse.ArgumentParser(description="ChargeLink Desktop (PC)")
    parser.add_argument("--host", default="0.0.0.0", help="Interfaz a escuchar (default 0.0.0.0)")
    parser.add_argument("--port", type=int, default=None, help="Puerto WebSocket (default 8765)")
    parser.add_argument("--no-gui", action="store_true", help="No abrir la ventana (solo consola)")
    args = parser.parse_args()

    if not acquire_single_instance():
        msg = "ChargeLink Desktop ya esta en ejecucion."
        print(msg)
        if HAS_TK:
            try:
                root = tk.Tk()
                root.withdraw()
                messagebox.showwarning("ChargeLink Desktop", msg)
                root.destroy()
            except Exception:  # pragma: no cover
                pass
        return

    cfg = load_settings()
    if args.port is not None:
        cfg["port"] = args.port
    save_settings(cfg)

    if cfg.get("autostart", True):
        set_autostart(True)

    store = SessionStore()

    server_thread = threading.Thread(
        target=run_server,
        args=(args.host, cfg["port"], store),
        daemon=True,
    )
    server_thread.start()

    stop_beacon = threading.Event()
    beacon_thread = threading.Thread(
        target=beacon_loop, args=(cfg["port"], stop_beacon), daemon=True
    )
    beacon_thread.start()

    threading.Thread(
        target=update_loop, args=(cfg, stop_beacon), daemon=True
    ).start()

    print("=" * 62)
    print(f"  ChargeLink Desktop {APP_VERSION} - Notificaciones de bateria en tu PC")
    print("=" * 62)
    for ip in local_ips():
        print(f"    - {ip}   (usa esta IP en el telefono o deja que lo detecte)")
    print(f"  Puerto: {cfg['port']}")
    print(f"  Token:  {TOKEN}")
    print()

    if not args.no_gui and HAS_TK:
        DesktopApp(cfg, store).run()
    else:
        ConsoleMode(cfg, store).run()


if __name__ == "__main__":
    main()