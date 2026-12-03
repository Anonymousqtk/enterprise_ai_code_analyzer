# P08 sandbox threat model (bounded developer probe)

## Trust boundaries
- User's uploaded ZIP/source is untrusted; P08 NEVER extracts it, mounts it into a container, sends it to the probe, executes it, interprets its text as plugin policy, or logs it.
- P07 source index is project-scoped. POST input: opaque pluginId and snapshot UUID only; both matched against approved server-owned registry and authorized project index.
- `plugin:run` is only in owner, manager and developer roles scoped by P03 IAM. Registry and history GET use P03 `project:read`.
- Server-chosen fixed Python probe script sees two numeric values (files, lines). No client-supplied command, image, URL, cwd, environment override, mount or tool arguments.
- Docker command uses `--pull=never`, image SHA-256 digest pin, `--network=none`, `--read-only`, `--cap-drop=ALL`, `--security-opt=no-new-privileges`, `--pids-limit=32`, `--memory=96m`, `--cpus=0.25`, non-root user and tmpfs `noexec,nosuid`. Runtime hard timeout 15 seconds; at most 2 simultaneous probes.
- Docker env `DOCKER_HOST` or `DOCKER_CONTEXT` overrides cause fail-closed. Operators must separately audit Docker Desktop daemon, default context, kernel and image contents.
- When sandbox disabled (default), missing pinned image or Docker missing, do not fallback to in-process JVM or shell. Record BLOCKED/FAILED with safe constant reason, not arbitrary stderr.
- PostgreSQL audit records immutable plugin version, indexed SHA, actor identity, scope, counts and bounded outcome. No client mutation/deletion endpoint.

## Not production certified
Docker socket is highly privileged; backend deployment must NOT have production Docker socket access, rootful worker rights or unrestricted plugin execution. This is a developer-controlled proof of isolation for a trusted metadata-only probe, not an approved sandbox for arbitrary untrusted code. Future production worker architecture requires separate orchestrator, microVM or hardened sandbox policy, policy attestation, image signing, quota, queue, cancellation and independent penetration tests.
