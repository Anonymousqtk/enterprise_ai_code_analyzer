#!/usr/bin/env python3
"""Real headless-Chromium smoke test for P00, no application dependencies.

Uses installed Chrome/Chromium on GitHub's Ubuntu runner. Generates two
screenshots as artifacts. This is a render smoke test, not a full WCAG audit.
"""
from __future__ import annotations

from contextlib import contextmanager
from http.server import SimpleHTTPRequestHandler, ThreadingHTTPServer
from pathlib import Path
import shutil
import subprocess
import sys
import tempfile
import threading

ROOT = Path(__file__).resolve().parents[2]
OUT = ROOT / "p00-browser-artifacts"


class RepoHandler(SimpleHTTPRequestHandler):
    def __init__(self, *args, **kwargs):
        super().__init__(*args, directory=str(ROOT), **kwargs)

    def log_message(self, *_args):
        pass


@contextmanager
def local_server():
    server = ThreadingHTTPServer(("127.0.0.1", 0), RepoHandler)
    thread = threading.Thread(target=server.serve_forever, daemon=True)
    thread.start()
    try:
        yield "http://127.0.0.1:" + str(server.server_port) + "/p00/"
    finally:
        server.shutdown()
        server.server_close()
        thread.join(timeout=5)


def run_chrome(chrome: str, url: str, width: int, height: int, path: Path) -> str:
    with tempfile.TemporaryDirectory() as profile:
        args = [
            chrome, "--headless", "--no-sandbox", "--disable-gpu",
            "--disable-dev-shm-usage", "--hide-scrollbars",
            "--no-first-run", "--no-default-browser-check",
            "--virtual-time-budget=5000",
            "--user-data-dir=" + profile,
            "--window-size=" + str(width) + "," + str(height),
            "--screenshot=" + str(path),
            "--dump-dom", url,
        ]
        completed = subprocess.run(args, stdout=subprocess.PIPE, stderr=subprocess.PIPE,
                                   text=True, timeout=75, check=False)
    if completed.returncode != 0:
        raise RuntimeError("Chrome failed: " + completed.stderr[-1200:])
    if not path.is_file() or path.stat().st_size < 2000:
        raise RuntimeError("Missing/empty screenshot: " + str(path))
    return completed.stdout


def main() -> int:
    chrome = next((p for p in (shutil.which("google-chrome"), shutil.which("chromium"),
                              shutil.which("chromium-browser")) if p), None)
    if not chrome:
        print("FAIL: Chrome/Chromium executable not installed", file=sys.stderr)
        return 1

    OUT.mkdir(exist_ok=True)
    with local_server() as url:
        for width, height, name in ((1440, 900, "desktop.png"), (390, 844, "mobile.png")):
            dom = run_chrome(chrome, url, width, height, OUT / name)
            for expected in ('id="metric-deliverables">9<', 'id="metric-implemented">8<',
                             'Repository snapshot', 'Lean SDD &amp; agent governance',
                             'Approval needed'):
                if expected not in dom:
                    print("FAIL: " + name + " missing hydrated value: " + expected,
                          file=sys.stderr)
                    return 1
            if "Snapshot unavailable" in dom:
                print("FAIL: " + name + " failed to load local data", file=sys.stderr)
                return 1
            print("OK: rendered " + name + " with hydrated snapshot")
    print("P00 real-browser smoke passed; screenshots in " + str(OUT))
    return 0


if __name__ == "__main__":
    raise SystemExit(main())
