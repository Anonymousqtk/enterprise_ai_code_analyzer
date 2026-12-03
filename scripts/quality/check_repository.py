#!/usr/bin/env python3
"""Offline, dependency-free P00 repository integrity checks.

Not a security scanner or code analyzer. Validates only foundational artifacts.
"""
from __future__ import annotations

import json
from pathlib import Path

ROOT = Path(__file__).resolve().parents[2]
REQUIRED = [
    "README.md", "AGENTS.md", ".ai/constitution.md",
    ".ai/rules/WORKFLOW.md", ".ai/rules/BACKEND_STANDARD.md",
    ".ai/rules/FRONTEND_STANDARD.md", ".ai/rules/REUSE_REFACTOR.md",
    ".ai/rules/ANTI_GARBAGE.md", ".ai/rules/CODE_LIMITS.json",
    ".ai/state/CHECKPOINT.json", ".ai/state/HANDOVER.md",
    "docs/product/PRODUCT_SPEC_V4.md", "docs/architecture/ARCHITECTURE.md",
    "docs/architecture/DECISIONS.md", "docs/database/DATABASE_STANDARD.md",
    "docs/security/SECURITY_MODEL.md", "docs/plugins/PLUGIN_CONTRACT.md",
    "docs/code-review/REVIEW_ENGINE.md", "docs/roadmap/PHASES.md",
    "docs/acceptance/P00.md", ".github/workflows/foundation-checks.yml",
]
def validate(root: Path = ROOT) -> list[str]:
    errors: list[str] = []
    for name in REQUIRED:
        file = root / name
        if not file.is_file() or not file.read_text(encoding="utf-8").strip():
            errors.append(f"missing or empty: {name}")
    for name in (".ai/state/CHECKPOINT.json", ".ai/rules/CODE_LIMITS.json"):
        file = root / name
        if file.exists():
            try:
                content = json.loads(file.read_text(encoding="utf-8"))
                if content.get("schemaVersion") != 1:
                    errors.append(f"invalid schemaVersion: {name}")
            except (json.JSONDecodeError, UnicodeDecodeError) as ex:
                errors.append(f"invalid JSON: {name}: {ex}")
    return errors

if __name__ == "__main__":
    found = validate()
    if found:
        for item in found:
            print(f"FAIL: {item}")
        raise SystemExit(1)
    print(f"OK: {len(REQUIRED)} required foundation files verified")
