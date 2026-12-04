#!/usr/bin/env python3
"""Anonymous P10 route render smoke; not an authenticated scan or sandbox certification."""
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
            app.UI="http://127.0.0.1:5173/#java-analysis"
            for size,name in (("1440,900","p10-java-desktop.png"),
                              ("390,844","p10-java-mobile.png")):
                dom=app.snapshot(chrome,name,size)
                if ("JAVA CODE REVIEW" not in dom or "Java Analysis" not in dom
                        or "CẦN LÀM TIẾP" not in dom
                        or "Công cụ phân tích" not in dom
                        or "Độ bao phủ" not in dom
                        or "KẾT QUẢ CẦN XỬ LÝ" not in dom):
                    raise RuntimeError("P10 Java Analysis route not hydrated")
                print("PASS "+name+" (anonymous route render only)")
        return 0
    except (OSError,RuntimeError,ValueError) as error:
        print("FAIL "+str(error),file=sys.stderr)
        return 1
if __name__=="__main__":
    raise SystemExit(main())
