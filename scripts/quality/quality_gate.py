#!/usr/bin/env python3
"""Offline P00 quality gate; not a comprehensive SAST or secret scanner."""
from __future__ import annotations

import json
from pathlib import Path
import re
import subprocess

ROOT = Path(__file__).resolve().parents[2]
BAD_FILENAMES = re.compile(
    r"(^|/)(\.env(?!\.example$)(?:\.[^/]+)?|id_rsa|id_ed25519|.*\.(pem|p12|pfx|key)|secrets?\.json)$", re.I
)
SOURCE_EXTENSIONS = {".py", ".js", ".mjs", ".ts", ".tsx", ".jsx", ".java", ".cs", ".css"}
SECRET_SIGNATURES = [
    ("private key", re.compile(r"-----BEGIN (?:RSA |EC |OPENSSH )?PRIVATE KEY-----")),
    ("GitHub token", re.compile(r"gh[pousr]_[A-Za-z0-9_]{25,}")),
    ("AWS key", re.compile(r"AKIA[0-9A-Z]{16}")),
]


def classify(path: Path, limits: dict) -> int | None:
    suffix = path.suffix.lower()
    if suffix == ".java":
        name = path.stem
        group = next((kind for kind in limits["backend"] if name.endswith(kind)), "Service")
        return limits["backend"][group]["hard"]
    if suffix in {".tsx", ".jsx"}:
        name = path.stem.lower()
        kind = "Page" if "page" in name else "UIComponent"
        return limits["frontend"][kind]["hard"]
    if suffix in {".ts", ".js", ".mjs"} and "frontend" in path.parts:
        return limits["frontend"]["Utility"]["hard"]
    if suffix == ".css" and "frontend" in path.parts:
        return limits["frontend"]["CSS"]["hard"]
    return None


def logical_lines(content: str, suffix: str) -> int:
    if suffix in {".py", ".sh", ".yaml", ".yml"}:
        return sum(bool(line.strip()) and not line.lstrip().startswith("#") for line in content.splitlines())
    return sum(bool(line.strip()) and not line.lstrip().startswith(("//", "*", "/*", "*/")) for line in content.splitlines())


def validate(root: Path = ROOT, paths: list[str] | None = None) -> list[str]:
    errors: list[str] = []
    limits = json.loads((root / ".ai/rules/CODE_LIMITS.json").read_text(encoding="utf-8"))
    if paths is None:
        result = subprocess.run(["git", "ls-files", "-z"], cwd=root, capture_output=True, check=False)
        if result.returncode:
            return ["Git index unavailable: repository must be checked out"]
        paths = [name.decode("utf-8") for name in result.stdout.split(b"\0") if name]
    for name in paths:
        if BAD_FILENAMES.search(name):
            errors.append("Forbidden tracked secret-like path: " + name)
        file = root / name
        if not file.exists() or not file.is_file() or file.is_symlink():
            errors.append("Missing, non-file or symlink tracked path: " + name)
            continue
        if file.suffix.lower() not in SOURCE_EXTENSIONS:
            continue
        try:
            content = file.read_text(encoding="utf-8")
        except UnicodeError:
            errors.append("Non-UTF-8 code file: " + name)
            continue
        for label, pattern in SECRET_SIGNATURES:
            if pattern.search(content):
                errors.append("Possible " + label + " in " + name)
        hard = classify(Path(name), limits)
        if hard is not None and logical_lines(content, file.suffix.lower()) > hard:
            errors.append("File exceeds hard LOC cap (" + str(hard) + "): " + name)
    return errors


if __name__ == "__main__":
    results = validate()
    if results:
        for message in results:
            print("FAIL: " + message)
        raise SystemExit(1)
    print("OK: P00 source hygiene / applicable file-size checks")
