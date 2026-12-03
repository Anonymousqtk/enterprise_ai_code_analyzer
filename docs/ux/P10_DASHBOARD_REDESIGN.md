# P10: Project Quality Dashboard — UX specification

## Goal
A person can open Java Analysis and answer:
1. Which organization, project, source snapshot and policy am I assessing?
2. What genuinely ran, and what is still missing?
3. Which signals deserve verification, at which file and line?
4. What should I do next?

## Screen sequence

1. **Project context**: clear organization/project names; manual UUIDs hidden in an advanced section. All options come from authorized APIs, not placeholders.
2. **Project health headline**: verdict from GET /coverage, separately from a raw scan status. Do not equate zero findings or a COMPLETE run to secure code.
3. **KPI cards**: total snapshot files, scanned/expected Java, executed/enabled rules and possible findings. Missing data uses a dash, never invented zero.
4. **Action queue**: derived from exact state. Missing scope/source/index/policy, legacy unverified runs, skipped files, unsupported rules, no-Java snapshot, findings and files outside P10 are explicitly explained with contextual navigation.
5. **Run setup**: readable source names, dates, policy versions, index readiness and a run button disabled until source/policy/index are valid.
6. **Run history**: date, analyzer version, source name, policy version, file count and findings. Selecting a run also switches to that run's exact source snapshot and policy.
7. **Coverage evidence**: searchable file list, filters (all, skipped, scanned), rule manifest and a collapsible audit section with source hash, analyzer version and IDs.
8. **Findings**: text, severity and rule filters; full path + line; cautious remediation guidance without declaring heuristic signals to be confirmed vulnerabilities.
9. **Mobile**: content stacks to one column, horizontal table scrolling where necessary; clearly labeled buttons and keyboard focus.

## Veracity and limits
- Verdicts use server-provided `VERIFIED_LIMITED`, `INCOMPLETE`, `UNVERIFIED`; text must explain that P10 only provides three lexical Java heuristics.
- Zero findings is NOT evidence of zero defects. Any result not backed by a `/coverage` response should remain unverified in the UI.
- Records older than the V11 coverage schema cannot gain evidence retroactively.
- No fictitious risk score, build status, false-positive rate, AST coverage, SQL performance, or “safe” badge is displayed.
- `P10` does not analyze non-Java source; such files are called out, not silently included in Java coverage.
- All actions connect to existing screens. Future-phase capabilities are presented as limits, never live buttons.

## Manual acceptance
- Navigate `/#java-analysis`; page clearly shows initial “no project/no result” guidance without authenticated data.
- In Keycloak owner session select organization/project by name, then source and policy by name.
- For unindexed source: button disabled and guidance to Source Explorer.
- For policy v1 with five enabled rules: list 3/5 executed, 2 unsupported, and an action.
- For run with skipped files: precise count and filter for skipped file reasons; no blanket PASS.
- For a historical run without manifests: UNVERIFIED and call to rescan.
- For a run with 0 findings: empty state explicitly says this does not establish safety.
- Change history run: selected source/policy and details match that run, without cross-run mixing.
- Check mobile 390px width and desktop; keyboard focus, labels, no horizontal page overflow.
- Verify P00–P09 continue to work and P10 backend tests remain green.
