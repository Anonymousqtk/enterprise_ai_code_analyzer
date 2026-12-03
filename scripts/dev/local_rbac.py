#!/usr/bin/env python3
"""Local-only PostgreSQL IAM bootstrap; secrets and users never committed.

init -> create random DB credentials and org/project UUIDs in .local/rbac/
show -> print nonsecret organization/project IDs
bootstrap --subject <OIDC_SUB> -> register signed-in user and grant first owner
provision --subject <OIDC_SUB> -> create additional identity with NO roles
"""
from __future__ import annotations

import argparse
import json
import os
from pathlib import Path
import secrets
import subprocess
import sys
import uuid

ROOT = Path(__file__).resolve().parents[2]
DIR = ROOT / ".local/rbac"
SETTINGS = DIR / "settings.json"
ENV = DIR / "db.env"
ISSUER = "http://127.0.0.1:8180/realms/atlas-dev"


def private_file(path: Path, value: str) -> None:
    fd = os.open(str(path), os.O_WRONLY | os.O_CREAT | os.O_EXCL, 0o600)
    with os.fdopen(fd, "w", encoding="utf-8") as file:
        file.write(value)


def initialize() -> dict:
    if SETTINGS.exists() or ENV.exists():
        raise RuntimeError("P03 local settings already exist. Refusing to overwrite.")
    DIR.mkdir(parents=True, exist_ok=True)
    config = {
        "database": "atlas_iam",
        "user": "atlas_dev",
        "password": secrets.token_urlsafe(36),
        "organizationId": str(uuid.uuid4()),
        "projectId": str(uuid.uuid4()),
        "issuer": ISSUER,
    }
    private_file(SETTINGS, json.dumps(config, indent=2) + "\n")
    private_file(ENV, "POSTGRES_DB=" + config["database"] + "\n"
                 + "POSTGRES_USER=" + config["user"] + "\n"
                 + "POSTGRES_PASSWORD=" + config["password"] + "\n")
    return config


def settings() -> dict:
    return json.loads(SETTINGS.read_text(encoding="utf-8"))


def sql_bootstrap(config: dict, subject: str, grant_owner: bool) -> str:
    # Values are substituted safely by psql :'subject' quoted-literal support.
    body = """
    begin;
    insert into iam_principal(issuer,subject)
      values (:'issuer',:'subject') on conflict (issuer,subject) do nothing;
    """
    if grant_owner:
        body += """
        insert into iam_organization(id,name)
          values (:'org'::uuid,'ATLAS Local Organization')
          on conflict(id) do nothing;
        insert into iam_project(id,organization_id,name)
          values (:'project'::uuid,:'org'::uuid,'ATLAS Local Project')
          on conflict(id) do nothing;
        insert into iam_membership(principal_id,organization_id,project_id,role_id)
        select u.id, :'org'::uuid, null, r.id
        from iam_principal u cross join iam_role r
        where u.issuer=:'issuer' and u.subject=:'subject' and r.code='ORG_OWNER'
          and not exists (
            select 1 from iam_membership m
            where m.principal_id=u.id and m.organization_id=:'org'::uuid
              and m.project_id is null and m.role_id=r.id
          );
        """
    return body + "\ncommit;\n"


def run_psql(config: dict, subject: str, grant_owner: bool) -> None:
    if not subject or len(subject) > 256 or any(ord(c) < 32 for c in subject):
        raise ValueError("OIDC subject must be a valid nonempty identifier up to 256 chars")
    cmd = [
        "docker", "compose", "--env-file", str(ENV),
        "-f", str(ROOT / "compose.rbac.yml"), "exec", "-T", "postgres",
        "psql", "-X", "-v", "ON_ERROR_STOP=1",
        "-v", "issuer=" + config["issuer"], "-v", "subject=" + subject,
        "-v", "org=" + config["organizationId"],
        "-v", "project=" + config["projectId"],
        "-U", config["user"], "-d", config["database"]
    ]
    result = subprocess.run(cmd, input=sql_bootstrap(config,subject,grant_owner),
                            text=True, capture_output=True, timeout=40, check=False)
    if result.returncode:
        # Don't dump SQL/user input or credentials into logs.
        raise RuntimeError("IAM SQL bootstrap failed. Confirm backend Flyway migration ran; "
                           "PostgreSQL is healthy; subject copied from /#identity.")
    print("OK: local OIDC subject provisioned" + (" with ORG_OWNER grant" if grant_owner else " without grants"))


def main(argv: list[str] | None = None) -> int:
    parser = argparse.ArgumentParser(description="ATLAS local-only IAM bootstrap")
    sub = parser.add_subparsers(dest="action", required=True)
    sub.add_parser("init")
    sub.add_parser("show")
    cp = sub.add_parser("bootstrap")
    cp.add_argument("--subject", required=True)
    add = sub.add_parser("provision")
    add.add_argument("--subject", required=True)
    args = parser.parse_args(argv)
    try:
        if args.action == "init":
            initialize()
            print("Created random PostgreSQL credentials and org/project IDs under .local/rbac/")
        elif args.action == "show":
            config = settings()
            print("Organization ID: " + config["organizationId"])
            print("Project ID: " + config["projectId"])
            print("Issuer: " + config["issuer"])
            print("DB: 127.0.0.1:5434 (credentials remain in .local/rbac/)")
        else:
            run_psql(settings(), args.subject, grant_owner=args.action == "bootstrap")
        return 0
    except (RuntimeError, OSError, ValueError, subprocess.TimeoutExpired) as error:
        print("FAIL: " + str(error), file=sys.stderr)
        return 1


if __name__ == "__main__":
    raise SystemExit(main())
