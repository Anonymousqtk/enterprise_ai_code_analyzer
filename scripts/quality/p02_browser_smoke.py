#!/usr/bin/env python3
"""P02 real-browser login-state smoke, default fail-closed profile only.

No fake IdP or mock login. Real OIDC provider E2E remains a separate acceptance gate.
"""
from __future__ import annotations

import json
import shutil
import sys
from urllib.error import HTTPError
from urllib.request import urlopen

import p01_browser_smoke as app

IDENTITY_URL = "http://127.0.0.1:5173/#identity"
PROFILE_URL = "http://127.0.0.1:8080/api/v1/identity/me"
CSRF_URL = "http://127.0.0.1:8080/api/v1/identity/csrf"


def main() -> int:
    chrome = next((name for name in ("google-chrome", "chromium", "chromium-browser")
                   if shutil.which(name)), None)
    if chrome is None:
        print("FAIL: Chrome/Chromium missing", file=sys.stderr)
        return 1
    try:
        with app.subprocesses():
            app.wait_for(app.API)
            app.wait_for(app.UI)
            try:
                with urlopen(PROFILE_URL, timeout=5) as response:
                    raise RuntimeError("Anonymous /me unexpectedly returned " + str(response.status))
            except HTTPError as err:
                if err.code != 401:
                    raise RuntimeError("Expected 401, got HTTP " + str(err.code)) from err
            csrf = json.loads(app.wait_for(CSRF_URL).decode("utf-8"))
            if csrf.get("headerName") != "X-CSRF-TOKEN" or not csrf.get("token"):
                raise RuntimeError("Missing CSRF header/token contract")

            app.UI = IDENTITY_URL
            for dimensions, filename in (
                ("1440,900", "identity-desktop.png"),
                ("390,844", "identity-mobile.png"),
            ):
                dom = app.snapshot(chrome, filename, dimensions)
                for expected in ("Manage your identity", "Not authenticated", "Đăng nhập với OIDC"):
                    if expected not in dom:
                        raise RuntimeError("Missing identity content " + expected + " in " + filename)
                print("OK: P02 anonymous identity UI " + filename)
            print("OK: private profile rejects anonymous caller; CSRF token available")
        return 0
    except (RuntimeError, ValueError, OSError) as ex:
        print("FAIL: " + str(ex), file=sys.stderr)
        return 1


if __name__ == "__main__":
    raise SystemExit(main())
