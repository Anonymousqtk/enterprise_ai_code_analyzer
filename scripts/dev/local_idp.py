#!/usr/bin/env python3
"""Generate a local, disposable Keycloak test realm without committing credentials.

Run once from any cwd: python scripts/dev/local_idp.py init
Sensitive files go under .local/ (gitignored). No outbound calls.
"""
from __future__ import annotations

import argparse
import json
import os
from pathlib import Path
import secrets
import sys

ROOT = Path(__file__).resolve().parents[2]
DIR = ROOT / ".local" / "keycloak"
CONFIG = DIR / "settings.json"
REALM = DIR / "realm.json"
ADMIN = DIR / "admin.env"
ISSUER = "http://127.0.0.1:8180/realms/atlas-dev"
CALLBACK = "http://127.0.0.1:8080/login/oauth2/code/enterprise"


def require_private(path: Path, text: str, *, container_readable: bool = False) -> None:
    # Refuse to overwrite credentials silently; avoid race overwrites.
    fd = os.open(str(path), os.O_WRONLY | os.O_CREAT | os.O_EXCL, 0o600)
    with os.fdopen(fd, "w", encoding="utf-8") as stream:
        stream.write(text)
    if container_readable and os.name == "posix":
        # Keycloak runs unprivileged in Docker. The generated import file must
        # be readable there; .local/ is gitignored and dev-only.
        path.chmod(0o644)


def initialize() -> dict:
    if any(f.exists() for f in (CONFIG, REALM, ADMIN)):
        raise RuntimeError("Local Keycloak files already exist. Use 'show'; never auto-reset identities.")
    DIR.mkdir(parents=True, exist_ok=True)
    client_secret = secrets.token_urlsafe(36)
    user_password = secrets.token_urlsafe(20)
    admin_password = secrets.token_urlsafe(28)
    settings = {
        "issuer": ISSUER,
        "clientId": "atlas-web",
        "clientSecret": client_secret,
        "apiAudience": "atlas-api",
        "testUsername": "atlas-tester",
        "testPassword": user_password,
        "adminUsername": "atlas-local-admin",
        "adminPassword": admin_password,
        "callback": CALLBACK,
    }
    realm = {
        "realm": "atlas-dev", "enabled": True, "displayName": "ATLAS Local Testing",
        "registrationAllowed": False, "resetPasswordAllowed": False,
        "loginWithEmailAllowed": True, "duplicateEmailsAllowed": False,
        "sslRequired": "none",
        "clients": [{
            "clientId": "atlas-web",
            "name": "ATLAS Spring Boot BFF local test",
            "enabled": True,
            "protocol": "openid-connect",
            "publicClient": False,
            "clientAuthenticatorType": "client-secret",
            "secret": client_secret,
            "standardFlowEnabled": True,
            "directAccessGrantsEnabled": False,
            "implicitFlowEnabled": False,
            "serviceAccountsEnabled": False,
            "redirectUris": [CALLBACK],
            "webOrigins": ["http://127.0.0.1:5173"],
            "attributes": {"pkce.code.challenge.method": "S256"},
            "protocolMappers": [{
                "name": "atlas-api-audience",
                "protocol": "openid-connect",
                "protocolMapper": "oidc-audience-mapper",
                "consentRequired": False,
                "config": {
                    "included.client.audience": "atlas-api",
                    "access.token.claim": "true",
                    "id.token.claim": "false",
                },
            }],
        }],
        "users": [{
            "username": "atlas-tester",
            "enabled": True,
            "emailVerified": True,
            "firstName": "Atlas",
            "lastName": "Tester",
            "email": "atlas-tester@example.invalid",
            "credentials": [{"type": "password", "value": user_password, "temporary": False}],
            "requiredActions": [],
        }],
    }
    # Created with exclusive and owner-only permissions on supported OSes.
    require_private(CONFIG, json.dumps(settings, ensure_ascii=False, indent=2) + "\n")
    require_private(REALM, json.dumps(realm, ensure_ascii=False, indent=2) + "\n",
                    container_readable=True)
    require_private(ADMIN, "KC_BOOTSTRAP_ADMIN_USERNAME=atlas-local-admin\n"
                    + "KC_BOOTSTRAP_ADMIN_PASSWORD=" + admin_password + "\n")
    return settings


def get_settings() -> dict:
    return json.loads(CONFIG.read_text(encoding="utf-8"))


def main() -> int:
    parser = argparse.ArgumentParser(description="ATLAS disposable local Keycloak dev identity")
    parser.add_argument("action", choices=["init", "show", "check"])
    args = parser.parse_args()
    try:
        if args.action == "init":
            initialize()
            print("Created local-only realm + random test credentials under .local/keycloak/")
            print("Run: python scripts/dev/local_idp.py show")
        elif args.action == "show":
            settings = get_settings()
            print("LOCAL TEST ONLY — never publish these credentials.")
            print("Keycloak Admin UI: http://127.0.0.1:8180/admin/")
            print("Issuer: " + settings["issuer"])
            print("Login page: http://127.0.0.1:5173/#identity")
            print("Test username: " + settings["testUsername"])
            print("Test password: " + settings["testPassword"])
            print("Local admin username: " + settings["adminUsername"])
            print("Local admin password: " + settings["adminPassword"])
        else:
            settings = get_settings()
            realm = json.loads(REALM.read_text(encoding="utf-8"))
            assert realm["realm"] == "atlas-dev"
            assert realm["clients"][0]["secret"] == settings["clientSecret"]
            assert realm["users"][0]["credentials"][0]["value"] == settings["testPassword"]
            assert realm["clients"][0]["redirectUris"] == [CALLBACK]
            assert realm["clients"][0]["protocolMappers"][0]["config"]["included.client.audience"] == "atlas-api"
            print("OK: local Keycloak test realm, client and credentials are consistent")
        return 0
    except (AssertionError, FileNotFoundError, RuntimeError, OSError, ValueError) as error:
        print("FAIL: " + str(error), file=sys.stderr)
        return 1


if __name__ == "__main__":
    raise SystemExit(main())
