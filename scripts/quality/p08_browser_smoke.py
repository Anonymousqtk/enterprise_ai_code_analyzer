#!/usr/bin/env python3
"""P08 Chromium desktop/mobile route smoke; no fake registry or sandbox claims."""
from __future__ import annotations
import shutil
import sys
import p01_browser_smoke as app

def main() -> int:
    chrome=next((name for name in ("google-chrome","chromium","chromium-browser")
                 if shutil.which(name)),None)
    if not chrome:
        print("FAIL: Chromium required",file=sys.stderr)
        return 1
    try:
        with app.subprocesses():
            app.wait_for(app.API)
            app.wait_for(app.UI)
            app.UI="http://127.0.0.1:5173/#plugins"
            for size,name in (("1440,900","p08-plugin-desktop.png"),
                              ("390,844","p08-plugin-mobile.png")):
                dom=app.snapshot(chrome,name,size)
                if "Plugin Center" not in dom or "Chọn Project" not in dom and "Chọn Project" not in dom:
                    raise RuntimeError("P08 Plugin Center route did not hydrate")
                print("PASS "+name+" (anonymous route render only)")
        return 0
    except (OSError,RuntimeError,ValueError) as error:
        print("FAIL "+str(error),file=sys.stderr)
        return 1

if __name__=="__main__":
    raise SystemExit(main())
