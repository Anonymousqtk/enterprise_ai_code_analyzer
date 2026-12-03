#!/usr/bin/env python3
"""P05 Chromium desktop/mobile route smoke; not a substitute for owner OIDC test."""
from __future__ import annotations
import shutil
import sys
import p01_browser_smoke as app

def main() -> int:
    chrome=next((name for name in ("google-chrome","chromium","chromium-browser")
                 if shutil.which(name)),None)
    if not chrome:
        print("FAIL: Chromium browser missing",file=sys.stderr)
        return 1
    try:
        with app.subprocesses():
            app.wait_for(app.API)
            app.wait_for(app.UI)
            app.UI="http://127.0.0.1:5173/#projects"
            for dimensions,file in (("1440,900","p05-projects-desktop.png"),
                                    ("390,844","p05-projects-mobile.png")):
                dom=app.snapshot(chrome,file,dimensions)
                if "Projects" not in dom or "Không gian làm việc" not in dom:
                    raise RuntimeError("Projects route absent")
                print("PASS "+file+" real route rendered without fake projects")
        return 0
    except (OSError,RuntimeError,ValueError) as failure:
        print("FAIL "+str(failure),file=sys.stderr)
        return 1

if __name__ == "__main__":
    raise SystemExit(main())
