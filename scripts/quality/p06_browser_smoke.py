#!/usr/bin/env python3
"""P06 desktop/mobile new-analysis route smoke; no fake upload or login claim."""
from __future__ import annotations
import shutil
import sys
import p01_browser_smoke as app

def main() -> int:
    chrome=next((name for name in ("google-chrome","chromium","chromium-browser")
                 if shutil.which(name)),None)
    if not chrome:
        print("FAIL: Chromium is required",file=sys.stderr)
        return 1
    try:
        with app.subprocesses():
            app.wait_for(app.API)
            app.wait_for(app.UI)
            app.UI="http://127.0.0.1:5173/#analysis"
            for size,name in (("1440,900","p06-intake-desktop.png"),
                              ("390,844","p06-intake-mobile.png")):
                dom=app.snapshot(chrome,name,size)
                if "New" not in dom or "Tiếp nhận snapshot" not in dom:
                    raise RuntimeError("New Analysis route failed to hydrate")
                print("PASS "+name+" (anonymous route render only)")
        return 0
    except (OSError,RuntimeError,ValueError) as error:
        print("FAIL "+str(error),file=sys.stderr)
        return 1

if __name__ == "__main__":
    raise SystemExit(main())
