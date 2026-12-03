#!/usr/bin/env python3
"""Offline P00 repository-contract validation; not a production security scanner."""
from __future__ import annotations

import json
from pathlib import Path
import re

ROOT = Path(__file__).resolve().parents[2]
REQUIRED = [
    "README.md", "AGENTS.md", ".ai/constitution.md",
    ".ai/rules/WORKFLOW.md", ".ai/rules/BACKEND_STANDARD.md",
    ".ai/rules/FRONTEND_STANDARD.md", ".ai/rules/REUSE_REFACTOR.md",
    ".ai/rules/ANTI_GARBAGE.md", ".ai/rules/CODE_LIMITS.json",
    ".ai/state/CHECKPOINT.json", ".ai/state/HANDOVER.md",
    "docs/product/PRODUCT_SPEC_V4.md", "docs/architecture/ARCHITECTURE.md",
    "docs/architecture/DECISIONS.md", "docs/database/DATABASE_STANDARD.md",
    "docs/security/SECURITY_MODEL.md", "docs/security/THREAT_MODEL.md",
    "docs/plugins/PLUGIN_CONTRACT.md", "docs/code-review/REVIEW_ENGINE.md",
    "docs/roadmap/PHASES.md", "docs/acceptance/P00.md",
    "docs/quality/QUALITY_GATE.md", "docs/quality/P00_TEST_MATRIX.md",
    "docs/ai/HANDOVER_PROTOCOL.md", "docs/ai/TOKEN_POLICY.md",
    ".ai/templates/TASK_TEMPLATE.md", "p00/index.html", "p00/styles.css",
    "p00/app.js", "p00/snapshot.json", "p00/README.md",
    "scripts/ai/state.py", "scripts/quality/quality_gate.py",
    ".github/workflows/foundation-checks.yml", "tests/test_state.py",
    "tests/test_quality_gate.py", "tests/dashboard.test.mjs",
    "scripts/quality/browser_smoke.py", "docs/architecture/ADR_RECOMMENDATIONS_P00.md"
]


def evidence_target(root: Path, target: str) -> Path:
    """Resolve local evidence only inside the Git working tree."""
    if not isinstance(target, str) or not target or "://" in target or target.startswith(("/", "\\\\")) or "\\\\" in target or "?" in target or "#" in target:
        raise ValueError("Unsafe evidence path")
    candidate = (root / "p00" / target).resolve()
    if not candidate.is_relative_to(root.resolve()):
        raise ValueError("Evidence escapes repository root")
    if not candidate.is_file():
        raise ValueError("Evidence file missing")
    return candidate


def validate(root: Path = ROOT) -> list[str]:
    errors = []
    for name in REQUIRED:
        file = root / name
        if not file.is_file() or file.is_symlink() or not file.read_text(encoding="utf-8").strip():
            errors.append("missing or empty: " + name)
    for name in (".ai/state/CHECKPOINT.json", ".ai/rules/CODE_LIMITS.json", "p00/snapshot.json"):
        file = root / name
        if file.is_file():
            try:
                content = json.loads(file.read_text(encoding="utf-8"))
                if content.get("schemaVersion") != 1:
                    errors.append("invalid schemaVersion: " + name)
            except (json.JSONDecodeError, UnicodeDecodeError) as ex:
                errors.append("invalid JSON: " + name + ": " + str(ex))
    snapshot = root / "p00/snapshot.json"
    if snapshot.is_file():
        try:
            data = json.loads(snapshot.read_text(encoding="utf-8"))
            ids = [row["id"] for row in data["deliverables"]]
            if len(set(ids)) != len(ids):
                errors.append("duplicate snapshot deliverable IDs")
            if any(row.get("status") not in {"implemented", "pending", "approval"} for row in data["deliverables"]):
                errors.append("invalid snapshot status")
            for row in data["deliverables"]:
                target = row.get("evidence", "")
                try:
                    evidence_target(root, target)
                except ValueError as ex:
                    errors.append("invalid evidence link: " + str(target) + " (" + str(ex) + ")")
            if data.get("phase") != "P00" or data.get("implementedProduct") is not False:
                errors.append("incorrect P00 stage claim")
            if not isinstance(data["checks"], list) or not isinstance(data["decisions"], list):
                errors.append("invalid snapshot checks or decisions")
        except (ValueError, KeyError, TypeError) as ex:
            errors.append("invalid snapshot contract: " + str(ex))
    html = root / "p00/index.html"
    if html.is_file():
        content = html.read_text(encoding="utf-8")
        ids = re.findall(r'\bid="([^"]+)"', content)
        if len(ids) != len(set(ids)):
            errors.append("duplicate dashboard HTML id")
        for reference in ('href="./styles.css"', 'src="./app.js"', 'id="main"', 'id="deliverable-filter"'):
            if reference not in content:
                errors.append("missing UI reference: " + reference)
    return errors


if __name__ == "__main__":
    found = validate()
    if found:
        for item in found:
            print("FAIL: " + item)
        raise SystemExit(1)
    print("OK: " + str(len(REQUIRED)) + " P00 required files and contracts verified")
