#!/usr/bin/env python3
"""GitHub CI only: start real OIDC-profile backend and validate readiness/401.

No credential printing, user password login or false browser-SSO claims.
"""
from __future__ import annotations

import json
from pathlib import Path
import os
import subprocess
import sys
import time
from urllib.request import urlopen
from urllib.error import HTTPError, URLError

ROOT = Path(__file__).resolve().parents[2]
SETTINGS = ROOT / ".local/keycloak/settings.json"
JARS = sorted((ROOT / "backend/target").glob("platform-api-*-SNAPSHOT.jar"))
JAR = JARS[-1] if JARS else ROOT / "backend/target/platform-api-unbuilt.jar"


def check() -> int:
    config = json.loads(SETTINGS.read_text(encoding="utf-8"))
    env = os.environ.copy()
    env.update({
        "SPRING_PROFILES_ACTIVE": "oidc",
        "OIDC_CLIENT_ID": config["clientId"],
        "OIDC_CLIENT_SECRET": config["clientSecret"],
        "OIDC_ISSUER_URI": config["issuer"],
        "OIDC_API_AUDIENCE": config["apiAudience"],
        "OIDC_REDIRECT_URI": config["callback"],
    })
    if not JAR.is_file():
        raise RuntimeError("P02 backend jar absent")
    proc = subprocess.Popen(["java", "-jar", str(JAR)], cwd=ROOT, env=env,
                            stdout=subprocess.DEVNULL, stderr=subprocess.DEVNULL)
    try:
        status_url = "http://127.0.0.1:8080/api/v1/platform/status"
        for count in range(80):
            if proc.poll() is not None:
                raise RuntimeError("Spring Boot OIDC profile exited unexpectedly")
            try:
                with urlopen(status_url, timeout=2) as response:
                    data = json.load(response)
                if data.get("status") == "FOUNDATION_READY":
                    break
            except (URLError, TimeoutError, ValueError):
                pass
            time.sleep(1)
        else:
            raise RuntimeError("Spring Boot OIDC profile did not become ready")
        try:
            urlopen("http://127.0.0.1:8080/api/v1/identity/me", timeout=5)
            raise RuntimeError("Anonymous profile unexpectedly allowed")
        except HTTPError as error:
            if error.code != 401:
                raise RuntimeError("Expected 401 from /me; got " + str(error.code))
        print("PASS: real Keycloak discovery + Spring Boot OIDC profile starts; anonymous /me denied")
        print("NOTE: complete browser login/logout must still be checked manually.")
        return 0
    finally:
        proc.terminate()
        try:
            proc.wait(timeout=10)
        except subprocess.TimeoutExpired:
            proc.kill()
            proc.wait(timeout=5)


if __name__ == "__main__":
    try:
        raise SystemExit(check())
    except (RuntimeError, OSError, ValueError) as error:
        print("FAIL: " + str(error), file=sys.stderr)
        raise SystemExit(1)
