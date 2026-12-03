import json
import tempfile
import unittest
from pathlib import Path

from scripts.dev.local_idp import initialize, get_settings
from unittest.mock import patch


class LocalIdpTests(unittest.TestCase):
    def test_generated_secrets_match_imported_realm(self):
        with tempfile.TemporaryDirectory() as temp:
            folder = Path(temp) / "keycloak"
            with patch("scripts.dev.local_idp.DIR", folder), \
                 patch("scripts.dev.local_idp.CONFIG", folder / "settings.json"), \
                 patch("scripts.dev.local_idp.REALM", folder / "realm.json"), \
                 patch("scripts.dev.local_idp.ADMIN", folder / "admin.env"):
                settings = initialize()
                realm = json.loads((folder / "realm.json").read_text(encoding="utf-8"))
                self.assertEqual(realm["clients"][0]["secret"], settings["clientSecret"])
                self.assertEqual(realm["users"][0]["credentials"][0]["value"], settings["testPassword"])
                self.assertEqual(realm["clients"][0]["redirectUris"], [settings["callback"]])
                self.assertEqual(get_settings(), settings)
                self.assertFalse(realm["clients"][0]["directAccessGrantsEnabled"])
                self.assertFalse(realm["clients"][0]["publicClient"])
                with self.assertRaises(RuntimeError):
                    initialize()

    def test_secrets_are_random_between_independent_setup_runs(self):
        created = []
        for _ in range(2):
            with tempfile.TemporaryDirectory() as temp:
                folder = Path(temp) / "keycloak"
                with patch("scripts.dev.local_idp.DIR", folder), \
                     patch("scripts.dev.local_idp.CONFIG", folder / "settings.json"), \
                     patch("scripts.dev.local_idp.REALM", folder / "realm.json"), \
                     patch("scripts.dev.local_idp.ADMIN", folder / "admin.env"):
                    created.append(initialize()["clientSecret"])
        self.assertNotEqual(created[0], created[1])


if __name__ == "__main__":
    unittest.main()
