import json
import tempfile
import unittest
from pathlib import Path

from scripts.quality.quality_gate import BAD_FILENAMES, classify, logical_lines, validate

ROOT = Path(__file__).resolve().parents[1]


class QualityGateTests(unittest.TestCase):
    def test_secret_like_filenames(self):
        self.assertTrue(BAD_FILENAMES.search("service/.env.prod"))
        self.assertTrue(BAD_FILENAMES.search("certs/key.pem"))
        self.assertFalse(BAD_FILENAMES.search(".env.example"))

    def test_logical_line_counts(self):
        self.assertEqual(logical_lines("// comment\n\nconst x = 1;\n", ".js"), 1)

    def test_file_limit_classification(self):
        limits = json.loads((ROOT / ".ai/rules/CODE_LIMITS.json").read_text(encoding="utf-8"))
        self.assertEqual(
            classify(Path("backend/AccountController.java"), limits),
            limits["backend"]["Controller"]["hard"],
        )

    def test_detect_secret_in_code(self):
        with tempfile.TemporaryDirectory() as temp:
            root = Path(temp)
            (root / ".ai/rules").mkdir(parents=True)
            (root / ".ai/rules/CODE_LIMITS.json").write_text(
                (ROOT / ".ai/rules/CODE_LIMITS.json").read_text(encoding="utf-8"), encoding="utf-8"
            )
            marker = "-----BEGIN " + "PRIVATE KEY-----"
            (root / "bad.js").write_text('const s = "' + marker + '";', encoding="utf-8")
            result = validate(root=root, paths=["bad.js"])
            self.assertTrue(any("private key" in item for item in result))

    def test_normal_file_passes(self):
        with tempfile.TemporaryDirectory() as temp:
            root = Path(temp)
            (root / ".ai/rules").mkdir(parents=True)
            (root / ".ai/rules/CODE_LIMITS.json").write_text(
                (ROOT / ".ai/rules/CODE_LIMITS.json").read_text(encoding="utf-8"), encoding="utf-8"
            )
            (root / "fine.js").write_text("const x = 1;", encoding="utf-8")
            self.assertEqual(validate(root=root, paths=["fine.js"]), [])


if __name__ == "__main__":
    unittest.main()
