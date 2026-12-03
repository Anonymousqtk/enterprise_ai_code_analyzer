#!/usr/bin/env python3
"""P01 browser/API integration smoke test on developer or CI machine.

Requires: built backend jar, npm dependencies, Chrome/Chromium, Java 21.
Starts backend and Vite loopback servers; verifies online and offline UI states.
This is a smoke test, not exhaustive usability/security testing.
"""
from __future__ import annotations

from contextlib import contextmanager
from pathlib import Path
import json
import shutil
import subprocess
import sys
import tempfile
import time
from urllib.error import URLError
from urllib.request import urlopen

ROOT = Path(__file__).resolve().parents[2]
ARTIFACTS = ROOT / "p01-browser-artifacts"
API = "http://127.0.0.1:8080/api/v1/platform/status"
UI = "http://127.0.0.1:5173/"
JARS = sorted((ROOT / "backend/target").glob("platform-api-*-SNAPSHOT.jar"))
JAR = JARS[-1] if JARS else ROOT / "backend/target/platform-api-unbuilt.jar"


def wait_for(url: str, timeout: float = 55) -> bytes:
    deadline = time.monotonic() + timeout
    while time.monotonic() < deadline:
        try:
            with urlopen(url, timeout=2) as response:
                if response.status == 200:
                    return response.read()
        except (URLError, TimeoutError, ConnectionError):
            pass
        time.sleep(0.7)
    raise RuntimeError("Timed out waiting for " + url)


@contextmanager
def subprocesses():
    if not JAR.is_file():
        raise RuntimeError("Build backend with mvn -f backend/pom.xml package first")
    commands = [
        (["java", "-jar", str(JAR)], ROOT),
        (["npm", "run", "dev", "--prefix", "frontend"], ROOT),
    ]
    children: list[subprocess.Popen] = []
    try:
        for args, cwd in commands:
            children.append(subprocess.Popen(args, cwd=cwd, stdout=subprocess.DEVNULL,
                                             stderr=subprocess.DEVNULL))
        yield children
    finally:
        for process in reversed(children):
            if process.poll() is None:
                process.terminate()
        for process in reversed(children):
            try:
                process.wait(timeout=10)
            except subprocess.TimeoutExpired:
                process.kill()
                process.wait(timeout=5)


def snapshot(chrome: str, filename: str, size: str) -> str:
    ARTIFACTS.mkdir(exist_ok=True)
    output = ARTIFACTS / filename
    with tempfile.TemporaryDirectory() as profile:
        command = [
            chrome, "--headless", "--no-sandbox", "--disable-gpu",
            "--disable-dev-shm-usage", "--no-first-run", "--disable-background-networking",
            "--user-data-dir=" + profile, "--virtual-time-budget=8000",
            "--window-size=" + size, "--screenshot=" + str(output),
            "--dump-dom", UI,
        ]
        result = subprocess.run(command, stdout=subprocess.PIPE, stderr=subprocess.PIPE,
                                text=True, timeout=85, check=False)
    if result.returncode != 0 or not output.is_file() or output.stat().st_size < 3000:
        raise RuntimeError("Headless Chrome failed for " + filename + ": " + result.stderr[-800:])
    return result.stdout


def main() -> int:
    chrome = next((name for name in ("google-chrome", "chromium", "chromium-browser")
                   if shutil.which(name)), None)
    if chrome is None:
        print("FAIL: Chrome/Chromium is required", file=sys.stderr)
        return 1
    try:
        with subprocesses() as processes:
            actual = json.loads(wait_for(API).decode("utf-8"))
            if actual.get("phase") != "P04" or actual.get("status") != "FOUNDATION_READY":
                raise RuntimeError("Unexpected Spring Boot response")
            wait_for(UI)
            for size, name in (("1440,900", "online-desktop.png"), ("390,844", "online-mobile.png")):
                dom = snapshot(chrome, name, size)
                if "API is responding" not in dom or "Runtime response validated" not in dom:
                    raise RuntimeError("Online dashboard not hydrated for " + name)
                print("OK: live API and browser rendering " + name)
            backend = processes[0]
            backend.terminate()
            backend.wait(timeout=10)
            dom = snapshot(chrome, "offline-desktop.png", "1440,900")
            if "Backend is unreachable" not in dom or "Not verified" not in dom:
                raise RuntimeError("Offline dashboard incorrectly claims a live API")
            print("OK: dashboard correctly reports backend outage")
    except (OSError, RuntimeError, ValueError, subprocess.TimeoutExpired) as ex:
        print("FAIL: " + str(ex), file=sys.stderr)
        return 1
    print("P01 API + browser integration smoke passed")
    return 0


if __name__ == "__main__":
    raise SystemExit(main())
