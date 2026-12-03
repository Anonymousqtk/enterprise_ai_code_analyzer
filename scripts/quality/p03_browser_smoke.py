#!/usr/bin/env python3
"""Read-only P03 role matrix browser smoke (anonymous state), not IdP E2E."""
from __future__ import annotations

import shutil
import sys
import p01_browser_smoke as app


def main() -> int:
    chrome = next((x for x in ("google-chrome", "chromium", "chromium-browser") if shutil.which(x)), None)
    if not chrome:
        print("FAIL: browser not available", file=sys.stderr)
        return 1
    try:
        with app.subprocesses():
            app.wait_for(app.API)
            app.wait_for(app.UI)
            app.UI = "http://127.0.0.1:5173/#access"
            for size, file in (("1440,900", "iam-desktop.png"), ("390,844", "iam-mobile.png")):
                dom = app.snapshot(chrome, file, size)
                if "Role &amp; " not in dom and "Permission Matrix" not in dom:
                    raise RuntimeError("Role & Permission Matrix route missing")
                if "Chưa chọn tổ chức" not in dom:
                    raise RuntimeError("Expected empty state without organization context")
                print("PASS: " + file + " role matrix rendered without fake grants")
        return 0
    except (RuntimeError, OSError, ValueError) as failure:
        print("FAIL: " + str(failure), file=sys.stderr)
        return 1


if __name__ == "__main__":
    raise SystemExit(main())
