#!/usr/bin/env python3
"""P10 engine-truth gate: no unimplemented analyzer may be represented as installed."""
from __future__ import annotations

import json
import re
from pathlib import Path

ROOT = Path(__file__).resolve().parents[2]
CONFIG = ROOT / "config/java-analysis/P10_ENGINE_CAPABILITY_MATRIX.json"
AST = ROOT / "backend/src/main/java/com/enterprise/codeintelligence/modules/javaanalysis/domain/JavaAstScanner.java"
ALLOWED = {"IMPLEMENTED_LIMITED", "EXPERIMENTAL_OPT_IN", "NOT_INTEGRATED", "FUTURE_PHASE"}


def validate(data: dict, ast_source: str) -> list[str]:
    errors: list[str] = []
    engines = data.get("engines", [])
    if data.get("schemaVersion") != 1:
        errors.append("schemaVersion must be 1")
    if data.get("scanReadiness") != "AST_ONLY":
        errors.append("scan readiness cannot claim deep analysis until proven by worker CI")
    ids = [item.get("id") for item in engines]
    if len(ids) != len(set(ids)):
        errors.append("duplicate engine id")
    if not engines:
        errors.append("missing engine list")
    if not isinstance(data.get("honestyContract"), str):
        errors.append("missing honesty contract")
    for item in engines:
        status = item.get("status")
        if status not in ALLOWED:
            errors.append(f"{item.get('id')}: unknown status {status}")
        if status not in {"IMPLEMENTED_LIMITED"} and item.get("rules"):
            errors.append(f"{item.get('id')}: uninstalled engine claims executable rules")
        if status == "EXPERIMENTAL_OPT_IN":
            supported = {"pmd-java": "PmdAnalysisController.java",
                         "checkstyle": "SourceEngineAnalysisController.java",
                         "semgrep": "SourceEngineAnalysisController.java",
                         "sonarqube": "ExternalAnalysisController.java",
                         "dependency-check": "ExternalAnalysisController.java"}
            file = supported.get(item.get("id"))
            if file is None or not (ROOT / "backend/src/main/java/com/enterprise/codeintelligence/modules/javaanalysis/api" / file).is_file():
                errors.append(f"{item.get('id')}: experimental status requires a real API controller")
        if status == "IMPLEMENTED_LIMITED" and item.get("id") != "java-ast":
            errors.append(f"{item.get('id')}: external engine requires integration proof")
        if status == "IMPLEMENTED_LIMITED":
            for code in item.get("rules", []):
                if not re.fullmatch(r"JAVA_[A-Z0-9_]+", code):
                    errors.append(f"{item.get('id')}: invalid rule identifier")
                if f'"{code}"' not in ast_source:
                    errors.append(f"{code}: missing actual AST rule declaration")
    ast = [item for item in engines if item.get("id") == "java-ast"]
    if len(ast) != 1 or ast[0]["status"] != "IMPLEMENTED_LIMITED":
        errors.append("current Java AST engine must be represented exactly once")
    modes = data.get("modeDefinitions", {})
    for name in ("FAST", "DEEP", "SECURITY", "CUSTOM"):
        if name not in modes:
            errors.append(f"missing mode {name}")
    for name, mode in modes.items():
        for engine in mode.get("target", []):
            if engine not in ids:
                errors.append(f"{name}: unknown target engine {engine}")
    for standard in data.get("standards", []):
        if standard.get("status") not in ("MAPPING_PLANNED", "PLANNED", "FUTURE_PHASE"):
            errors.append(f"{standard.get('id')}: no verified standards mapping implemented")
    return errors


def main() -> int:
    data = json.loads(CONFIG.read_text(encoding="utf-8"))
    source = AST.read_text(encoding="utf-8")
    errors = validate(data, source)
    if errors:
        for error in errors:
            print("FAIL:", error)
        return 1
    available = [e["id"] for e in data["engines"] if e["status"] == "IMPLEMENTED_LIMITED"]
    experimental = [e["id"] for e in data["engines"] if e["status"] == "EXPERIMENTAL_OPT_IN"]
    absent = [e["id"] for e in data["engines"] if e["status"] in ("NOT_INTEGRATED","FUTURE_PHASE")]
    print("PASS P10 engine truth gate")
    print("EXECUTABLE_LIMITED:", ", ".join(available))
    print("EXPERIMENTAL_NOT_VERIFIED:", ", ".join(experimental))
    print("NOT_EXECUTABLE:", ", ".join(absent))
    print("ENTERPRISE_DEEP_SCAN_READY: false")
    return 0


if __name__ == "__main__":
    raise SystemExit(main())
