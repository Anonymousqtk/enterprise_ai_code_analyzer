import json
import tempfile
import unittest
from pathlib import Path

from scripts.quality.check_repository import ROOT, REQUIRED, validate


class FoundationTests(unittest.TestCase):
    def test_foundation_documents_exist(self):
        self.assertEqual(validate(ROOT), [])

    def test_detection_of_missing_artifact(self):
        with tempfile.TemporaryDirectory() as tmp:
            self.assertTrue(validate(Path(tmp)))

    def test_checkpoint_contract(self):
        checkpoint = json.loads((ROOT / ".ai/state/CHECKPOINT.json").read_text(encoding="utf-8"))
        self.assertEqual(checkpoint["schemaVersion"], 1)
        self.assertTrue(checkpoint["nextAction"])
        self.assertIn(checkpoint["status"], {"documentation-in-progress", "ready-for-review", "accepted", "blocked"})

    def test_limits_are_not_zero(self):
        limits = json.loads((ROOT / ".ai/rules/CODE_LIMITS.json").read_text(encoding="utf-8"))
        for language in ("backend", "frontend"):
            for group in limits[language].values():
                self.assertGreater(group["warn"], 0)
                self.assertGreater(group["hard"], group["warn"])

    def test_unique_required_paths(self):
        self.assertEqual(len(REQUIRED), len(set(REQUIRED)))


if __name__ == "__main__":
    unittest.main()
