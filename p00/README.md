# P00 Development Control Center

This is a **working read-only static dashboard**, not the P01 application dashboard. It displays a committed repository snapshot, not live GitHub API/CI status; see live GitHub Actions for the latter.

From repository root run:

```bash
python -m http.server 8000
```

Visit `http://localhost:8000/p00/`. Needs no application backend, npm installation, API keys or external services. Remote web fonts are optional: system font fallbacks work offline.

To update status, edit `p00/snapshot.json` and validate it through CI. Do **not** mark unavailable technical functionality as implemented. The screen's "Implemented" status means the P00 artifact exists; pending architecture approvals are explicit.

Keyboard/visual QA checklist: tab navigation, skip link, filter behavior, horizontal overflow at narrow widths, no text overlap, readable statuses without relying on color, accessible copy button, reduced-motion support. Screenshot/UI browser verification is not asserted by automated Node tests.
