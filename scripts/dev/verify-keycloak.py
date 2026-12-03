#!/usr/bin/env python3
"""Read-only live OIDC discovery and anonymous API checks. No real user login simulated."""
from __future__ import annotations

import json
import sys
from urllib.error import HTTPError, URLError
from urllib.request import urlopen

ISSUER = "http://127.0.0.1:8180/realms/atlas-dev"


def main() -> int:
    try:
        with urlopen(ISSUER + "/.well-known/openid-configuration", timeout=8) as resp:
            metadata = json.load(resp)
        if metadata.get("issuer") != ISSUER:
            raise RuntimeError("OIDC issuer mismatch: " + str(metadata.get("issuer")))
        for name in ("authorization_endpoint", "token_endpoint", "jwks_uri"):
            if not metadata.get(name):
                raise RuntimeError("Missing OIDC endpoint " + name)
        print("OK: Keycloak issuer and OIDC endpoints available")

        with urlopen("http://127.0.0.1:8080/api/v1/platform/status", timeout=8) as resp:
            status = json.load(resp)
        if status.get("status") != "FOUNDATION_READY":
            raise RuntimeError("Backend platform status mismatch")
        print("OK: Spring Boot P02 running")

        try:
            with urlopen("http://127.0.0.1:8080/api/v1/identity/me", timeout=8):
                raise RuntimeError("Anonymous identity endpoint unexpectedly allowed")
        except HTTPError as exc:
            if exc.code != 401:
                raise RuntimeError("Anonymous /me expected HTTP 401, got " + str(exc.code))
        print("OK: anonymous identity endpoint returns HTTP 401")
        print("NEXT: Open http://127.0.0.1:5173/#identity in browser and sign in manually.")
        return 0
    except (URLError, TimeoutError, OSError, RuntimeError, ValueError) as exc:
        print("FAIL: " + str(exc), file=sys.stderr)
        return 1


if __name__ == "__main__":
    raise SystemExit(main())
