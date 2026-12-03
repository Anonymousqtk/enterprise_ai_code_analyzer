import argparse
import json
import tempfile
import unittest
from pathlib import Path
from unittest.mock import patch

from scripts.ai.state import StateError, atomic_write_json, evaluate, load_state, resume, checkpoint

SAMPLE = {
    "schemaVersion": 1, "phase": "P00", "taskId": "T-01", "status": "ready-for-review",
    "nextAction": "Inspect report", "pending": ["approval"], "completed": ["drafted"],
    "lastVerifiedBranch": "feat/v4-enterprise-foundation", "lastVerifiedCommit": "a" * 40
}
REPO = {"branch": "feat/v4-enterprise-foundation", "head": "b" * 40, "dirtyFiles": []}


class StateTests(unittest.TestCase):
    def test_resume_accepts_descendant(self):
        self.assertEqual(evaluate(SAMPLE, REPO, ancestry_checker=lambda a, b: True), [])

    def test_resume_blocks_divergent_history(self):
        self.assertTrue(any("diverged" in error for error in evaluate(SAMPLE, REPO, ancestry_checker=lambda a, b: False)))

    def test_cross_agent_wrong_branch_blocks(self):
        other = dict(REPO, branch="main")
        self.assertTrue(any("Branch mismatch" in error for error in evaluate(SAMPLE, other, ancestry_checker=lambda a, b: True)))

    def test_malformed_checkpoint_is_blocked(self):
        with tempfile.TemporaryDirectory() as temp:
            file = Path(temp) / "CHECKPOINT.json"
            file.write_text('{"schemaVersion":2}', encoding="utf-8")
            with self.assertRaises(StateError):
                load_state(file)

    def test_checkpoint_write_roundtrip(self):
        with tempfile.TemporaryDirectory() as temp:
            target = Path(temp) / "CHECKPOINT.json"
            atomic_write_json(target, SAMPLE)
            self.assertEqual(load_state(target)["taskId"], "T-01")
            self.assertEqual(list(Path(temp).glob(".checkpoint-*.json")), [])

    def test_strict_dirty_worktree_blocks(self):
        with tempfile.TemporaryDirectory() as temp:
            target = Path(temp) / "CHECKPOINT.json"
            state = dict(SAMPLE, lastVerifiedCommit=None)
            atomic_write_json(target, state)
            with patch("scripts.ai.state.inspect_repo", return_value=dict(REPO, dirtyFiles=[" M app.py"])):
                result = resume(root=Path(temp), path=target, strict_clean=True)
            self.assertEqual(result["decision"], "STOP_RECONCILE")

    def test_record_checkpoint_requires_correct_branch(self):
        with tempfile.TemporaryDirectory() as temp:
            target = Path(temp) / "CHECKPOINT.json"
            atomic_write_json(target, SAMPLE)
            args = argparse.Namespace(task=None, status=None, note=None, next_action=None)
            with patch("scripts.ai.state.inspect_repo", return_value=dict(REPO, branch="other")):
                with self.assertRaises(StateError):
                    checkpoint(args, root=Path(temp), path=target)


if __name__ == "__main__":
    unittest.main()
