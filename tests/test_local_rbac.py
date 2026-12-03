import json
import tempfile
import unittest
import uuid
from pathlib import Path
from unittest.mock import patch
from scripts.dev.local_rbac import initialize, sql_bootstrap


class LocalRbacTests(unittest.TestCase):
    def test_generated_db_credentials_are_private_and_unique(self):
        with tempfile.TemporaryDirectory() as tmp:
            directory = Path(tmp)
            with patch("scripts.dev.local_rbac.DIR", directory), \
                 patch("scripts.dev.local_rbac.SETTINGS", directory / "settings.json"), \
                 patch("scripts.dev.local_rbac.ENV", directory / "db.env"):
                first = initialize()
                config = json.loads((directory / "settings.json").read_text())
                self.assertEqual(first, config)
                uuid.UUID(config["organizationId"])
                uuid.UUID(config["projectId"])
                self.assertNotIn("password", (directory / "db.env").name)
                with self.assertRaises(RuntimeError):
                    initialize()

    def test_provision_never_grants_role(self):
        sql = sql_bootstrap({}, "user", grant_owner=False)
        self.assertIn("iam_principal", sql)
        self.assertNotIn("iam_membership", sql)
        self.assertNotIn("ORG_OWNER", sql)

    def test_owner_bootstrap_scope(self):
        sql = sql_bootstrap({}, "user", grant_owner=True)
        self.assertIn("iam_organization", sql)
        self.assertIn("iam_project", sql)
        self.assertIn("ORG_OWNER", sql)
        self.assertIn(":'subject'", sql)


if __name__ == "__main__":
    unittest.main()
