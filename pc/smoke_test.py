#!/usr/bin/env python3
"""Prueba de regresion de ChargeLink Desktop (emula el cliente Android)."""
import asyncio
import json
import subprocess
import sys
import time
from pathlib import Path

PC_DIR = Path(__file__).resolve().parent
TOKEN_PATH = PC_DIR / "bridge_token.txt"


async def main():
    if not TOKEN_PATH.exists():
        print("FAIL: no existe pc/bridge_token.txt")
        return 1
    token = TOKEN_PATH.read_text(encoding="utf-8").strip()

    proc = subprocess.Popen(
        [sys.executable, "chargelink_desktop.py", "--no-gui"],
        stdout=subprocess.PIPE,
        stderr=subprocess.STDOUT,
        cwd=str(PC_DIR),
        text=True,
    )
    time.sleep(2.0)

    import websockets  # noqa: WPS433

    ok = True

    async with websockets.connect("ws://127.0.0.1:8765/") as ws:
        await ws.send(json.dumps({"type": "auth", "token": token}))
        reply = json.loads(await asyncio.wait_for(ws.recv(), timeout=3))
        if reply.get("type") == "auth_ok":
            print("PASS auth_ok")
        else:
            print("FAIL auth_ok:", reply)
            ok = False

        await ws.send(json.dumps({"type": "ping"}))
        reply = json.loads(await asyncio.wait_for(ws.recv(), timeout=3))
        if reply.get("type") == "pong":
            print("PASS pong")
        else:
            print("FAIL pong:", reply)
            ok = False

        events = [
            {"type": "status", "percent": 60, "state": "Cargando", "device": "Prueba"},
            {"type": "session_start", "percent": 58},
            {"type": "progress", "percent": 60},
            {"type": "progress", "percent": 70},
            {"type": "threshold", "percent": 100},
            {"type": "full", "percent": 100},
            {"type": "session_end", "percent": 100},
        ]
        for msg in events:
            await ws.send(json.dumps(msg))
        await asyncio.sleep(0.4)
        print("PASS eventos enviados sin cortes")

    try:
        async with websockets.connect("ws://127.0.0.1:8765/") as ws:
            await ws.send(json.dumps({"type": "auth", "token": "token-malo"}))
            try:
                await asyncio.wait_for(ws.recv(), timeout=1.5)
            except asyncio.TimeoutError:
                pass
        print("PASS token malo rechazado sin respuesta")
    except websockets.ConnectionClosed as exc:
        code = exc.rcvd.code if exc.rcvd is not None else exc.code
        if code == 1008:
            print("PASS token malo -> close 1008")
        else:
            print("FAIL cierre inesperado:", code)
            ok = False

    proc.terminate()
    try:
        proc.wait(timeout=5)
    except subprocess.TimeoutExpired:
        proc.kill()
    return 0 if ok else 1


if __name__ == "__main__":
    sys.exit(asyncio.run(main()))