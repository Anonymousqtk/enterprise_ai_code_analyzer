#!/usr/bin/env python3
"""P01 source contract complements actual build and tests; no false SAST claims."""
from pathlib import Path

ROOT = Path(__file__).resolve().parents[2]
REQUIRED = [
    "backend/pom.xml", "backend/src/main/resources/application.yml",
    "backend/src/main/java/com/enterprise/codeintelligence/PlatformApplication.java",
    "backend/src/main/java/com/enterprise/codeintelligence/modules/platform/api/PlatformStatusController.java",
    "backend/src/main/java/com/enterprise/codeintelligence/modules/platform/api/PlatformStatusResponse.java",
    "backend/src/test/java/com/enterprise/codeintelligence/modules/platform/api/PlatformStatusControllerTest.java",
    "frontend/index.html", "frontend/package.json", "frontend/package-lock.json",
    "frontend/vite.config.ts", "frontend/src/main.tsx", "frontend/src/app/App.tsx",
    "frontend/src/pages/dashboard/DashboardPage.tsx",
    "frontend/src/shared/api/platform.ts", "frontend/src/styles/index.css",
    "docs/acceptance/P01.md", "scripts/quality/p01_browser_smoke.py",
]


def validate(root: Path = ROOT) -> list[str]:
    errors = []
    for item in REQUIRED:
        file = root / item
        if not file.is_file() or not file.read_text(encoding="utf-8").strip():
            errors.append("Missing P01 file: " + item)
    config = root / "backend/src/main/resources/application.yml"
    if config.is_file() and "show-details: never" not in config.read_text(encoding="utf-8"):
        errors.append("Actuator health details must be hidden")
    client = root / "frontend/src/shared/api/platform.ts"
    if client.is_file() and "fetch('/api/v1/platform/status'" not in client.read_text(encoding="utf-8"):
        errors.append("Frontend must consume real /api/v1/platform/status")
    return errors


if __name__ == "__main__":
    found = validate()
    if found:
        print("\n".join("FAIL: " + item for item in found))
        raise SystemExit(1)
    print("OK: P01 required files and API client contract verified")
