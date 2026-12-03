#!/usr/bin/env python3
"""P04 Chromium render/empty-state smoke, no synthetic authenticated data."""
from __future__ import annotations
import shutil
import sys
import p01_browser_smoke as application

def main() -> int:
    chrome = next((name for name in ("google-chrome","chromium","chromium-browser")
                   if shutil.which(name)), None)
    if not chrome:
        print("FAIL: Chrome or Chromium is required",file=sys.stderr)
        return 1
    try:
        with application.subprocesses():
            application.wait_for(application.API)
            application.wait_for(application.UI)
            application.UI = "http://127.0.0.1:5173/#catalog"
            for size,filename in (("1440,900","catalog-desktop.png"),
                                  ("390,844","catalog-mobile.png")):
                dom = application.snapshot(chrome, filename, size)
                if "Catalog Management" not in dom or "Chưa chọn tổ chức" not in dom:
                    raise RuntimeError("Catalog route did not hydrate expected empty state")
                print("PASS: "+filename+" without simulated business data")
        return 0
    except (RuntimeError,OSError,ValueError) as error:
        print("FAIL: "+str(error),file=sys.stderr)
        return 1

if __name__ == "__main__":
    raise SystemExit(main())
