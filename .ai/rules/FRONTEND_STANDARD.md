# Frontend standard (proposed)

React + TypeScript strict; app/pages/features/shared/design-system/locales. Named exports and accessible reusable components; page composes feature blocks, not API calls and business logic.

- Search first; prefer existing design-system primitives, tokens, feature components and hooks.
- Do not copy similar cards, filters, tables, charts, dialogs or forms across pages.
- Four abstraction levels: primitive → shared → feature → page template. Do not promote one-off components prematurely.
- Consistent typed API layer; loading/error/empty states; responsive layout; localization VI/EN.
- No arbitrary `any`, unsafe HTML, duplicate CSS, per-page hardcoded colors, unnecessary memoization or mock production results.
- Page warn 150/hard 250 logical lines; UI component 120/200; feature component 180/300; hook 100/180; API/store 150/250; utilities 100/200; types 150/250; CSS 200/350; tests 300/500.
- Design tokens proposed: navy #0F172A, teal #0F766E, danger #B91C1C, warning #B45309, positive #15803D, info #2563EB; Inter/IBM Plex Sans and JetBrains Mono; spacing 4/8/12/16/24/32/48px.
- Proposed gates: TypeScript, ESLint, Prettier, dependency graph, duplication, Vitest, Playwright, axe-core and verified performance runs.
