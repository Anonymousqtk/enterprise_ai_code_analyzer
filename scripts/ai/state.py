#!/usr/bin/env python3
"""Portable, offline agent checkpoint / resume / handover CLI.

No network, accounts, model calls, project-file deletion or arbitrary commands.
"""
from __future__ import annotations

import argparse
import json
import os
from pathlib import Path
import subprocess
import sys
import tempfile
from datetime import datetime, timezone

ROOT = Path(__file__).resolve().parents[2]
STATE_FILE = ROOT / ".ai/state/CHECKPOINT.json"


class StateError(ValueError):
    pass


def git(*args: str, root: Path = ROOT) -> tuple[int, str]:
    try:
        result = subprocess.run(["git", *args], cwd=root, text=True, capture_output=True, check=False, timeout=10)
    except (OSError, subprocess.TimeoutExpired) as ex:
        return 1, str(ex)
    return result.returncode, result.stdout.strip()


def inspect_repo(root: Path = ROOT) -> dict:
    code, branch = git("branch", "--show-current", root=root)
    _, head = git("rev-parse", "HEAD", root=root)
    _, dirty = git("status", "--porcelain", root=root)
    if code != 0 or not head or len(head) != 40:
        raise StateError("A local Git worktree is required for resume/checkpoint")
    return {"branch": branch or "(detached)", "head": head, "dirtyFiles": dirty.splitlines()}


def load_state(path: Path = STATE_FILE) -> dict:
    state = json.loads(path.read_text(encoding="utf-8"))
    if state.get("schemaVersion") != 1:
        raise StateError("Unsupported checkpoint schemaVersion")
    for field in ("phase", "taskId", "status", "nextAction"):
        if not isinstance(state.get(field), str) or not state[field].strip():
            raise StateError("Missing checkpoint field: " + field)
    for field in ("completed", "pending"):
        if not isinstance(state.get(field), list) or any(not isinstance(x, str) for x in state[field]):
            raise StateError("Expected string list: " + field)
    return state


def evaluate(state: dict, repo: dict, *, ancestry_checker=None) -> list[str]:
    failures: list[str] = []
    expected_branch = state.get("lastVerifiedBranch")
    if expected_branch and expected_branch != repo["branch"]:
        failures.append("Branch mismatch: expected " + expected_branch + ", actual " + repo["branch"])
    expected_commit = state.get("lastVerifiedCommit")
    if expected_commit:
        if len(expected_commit) != 40 or any(c not in "0123456789abcdef" for c in expected_commit.lower()):
            failures.append("Malformed checkpoint commit SHA")
        elif expected_commit != repo["head"]:
            if ancestry_checker is None or not ancestry_checker(expected_commit, repo["head"]):
                failures.append("HEAD diverged from checkpoint's last verified commit")
    return failures


def ancestor(expected: str, actual: str, *, root: Path = ROOT) -> bool:
    code, _ = git("merge-base", "--is-ancestor", expected, actual, root=root)
    return code == 0


def atomic_write_json(path: Path, data: dict) -> None:
    path.parent.mkdir(parents=True, exist_ok=True)
    handle, temp_name = tempfile.mkstemp(prefix=".checkpoint-", suffix=".json", dir=path.parent)
    try:
        with os.fdopen(handle, "w", encoding="utf-8") as stream:
            json.dump(data, stream, ensure_ascii=False, sort_keys=True, indent=2)
            stream.write("\n")
            stream.flush()
            os.fsync(stream.fileno())
        os.replace(temp_name, path)
    finally:
        if os.path.exists(temp_name):
            os.unlink(temp_name)


def resume(root: Path = ROOT, path: Path = STATE_FILE, strict_clean: bool = False) -> dict:
    state = load_state(path)
    repo = inspect_repo(root)
    failures = evaluate(state, repo, ancestry_checker=lambda a, b: ancestor(a, b, root=root))
    if strict_clean and repo["dirtyFiles"]:
        failures.append("Working tree has uncommitted changes: review before resuming")
    result = {
        "decision": "STOP_RECONCILE" if failures else "READ_SPEC_THEN_RESUME",
        "phase": state["phase"], "taskId": state["taskId"],
        "workflow": state.get("workflow"), "status": state["status"],
        "nextAction": state["nextAction"], "pending": state["pending"],
        "approvalRequired": state.get("approvalRequired", []),
        "branch": repo["branch"], "head": repo["head"],
        "dirtyFiles": repo["dirtyFiles"], "blockers": failures,
        "readFirst": ["AGENTS.md", ".ai/constitution.md", ".ai/rules/WORKFLOW.md", ".ai/state/CHECKPOINT.json"],
        "note": "Dirty files must be examined; STOP means do not edit or reset anything."
    }
    return result


def checkpoint(args: argparse.Namespace, root: Path = ROOT, path: Path = STATE_FILE) -> dict:
    state = load_state(path)
    repo = inspect_repo(root)
    blockers = evaluate(state, repo, ancestry_checker=lambda a, b: ancestor(a, b, root=root))
    if blockers:
        raise StateError("; ".join(blockers))
    state["lastVerifiedCommit"] = repo["head"]
    state["lastVerifiedBranch"] = repo["branch"]
    state["updatedAtUtc"] = datetime.now(timezone.utc).isoformat()
    state["taskId"] = args.task or state["taskId"]
    state["status"] = args.status or state["status"]
    state["nextAction"] = args.next_action or state["nextAction"]
    if args.note:
        state.setdefault("checkpointNotes", []).append(args.note)
    atomic_write_json(path, state)
    return {"saved": str(path), "taskId": state["taskId"], "head": repo["head"], "dirtyFiles": repo["dirtyFiles"]}


def handover(root: Path = ROOT, path: Path = STATE_FILE) -> str:
    report = resume(root=root, path=path)
    state = load_state(path)
    lines = [
        "# Generated AI handover (inspect before copying)", "",
        "## Git state",
        "- Decision: " + report["decision"],
        "- Branch: " + report["branch"],
        "- HEAD: " + report["head"],
        "- Dirty paths: " + (", ".join(report["dirtyFiles"]) or "none"), "",
        "## Task",
        "- Phase: " + state["phase"], "- Task: " + state["taskId"],
        "- Status: " + state["status"], "- Next action: " + state["nextAction"],
        "- Completed: " + ("; ".join(state["completed"]) or "none"),
        "- Pending: " + ("; ".join(state["pending"]) or "none"),
        "- Requires approval: " + ("; ".join(state.get("approvalRequired", [])) or "none"),
        "- Blockers: " + ("; ".join(report["blockers"]) or "none"), "",
        "## Incoming agent instructions",
        "Read AGENTS.md, constitution, workflow, checkpoint and relevant task/spec.",
        "Inspect git status/diff and actual tests; never discard dirty work.",
        "Do not execute a blocked task. Never claim unrun tests.", ""
    ]
    return "\n".join(lines)


def main(argv: list[str] | None = None) -> int:
    parser = argparse.ArgumentParser(description="Portable AI state continuity utilities")
    commands = parser.add_subparsers(dest="command", required=True)
    resume_cmd = commands.add_parser("resume", help="Inspect current checkpoint and git state")
    resume_cmd.add_argument("--strict-clean", action="store_true")
    cp = commands.add_parser("checkpoint", help="Record task checkpoint atomically")
    cp.add_argument("--task")
    cp.add_argument("--status")
    cp.add_argument("--next-action")
    cp.add_argument("--note")
    commands.add_parser("handover", help="Print transferable handover markdown to stdout")
    args = parser.parse_args(argv)
    try:
        if args.command == "resume":
            data = resume(strict_clean=args.strict_clean)
            print(json.dumps(data, ensure_ascii=False, indent=2))
            return 2 if data["blockers"] else 0
        if args.command == "checkpoint":
            print(json.dumps(checkpoint(args), ensure_ascii=False, indent=2))
            return 0
        if args.command == "handover":
            print(handover())
            return 2 if resume()["blockers"] else 0
    except (OSError, ValueError, json.JSONDecodeError) as ex:
        print("STOP_RECONCILE: " + str(ex), file=sys.stderr)
        return 2
    return 2


if __name__ == "__main__":
    raise SystemExit(main())
