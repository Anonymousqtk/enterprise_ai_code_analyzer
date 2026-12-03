# Enterprise design system proposal

Direction: modern minimal / evidence-first, inspired by familiar development tools but no brand cloning. 2 primary colors Navy `#0F172A`, Teal `#0F766E`; separate semantic palette for risk. Typeface Inter/IBM Plex Sans + JetBrains Mono. Spacing 4/8/12/16/24/32/48. Responsive grid, accessible keyboard/focus and WCAG 2.2 AA target, bilingual VI/EN.

Component catalog (implement **only when first required**): AppLayout, PageHeader, PageContainer, MetricCard, MetricGrid, DashboardSection, ChartCard, DataTable, TableToolbar, FilterBar, SearchInput, DateRangeFilter, FormField, FormSection, EmptyState, ErrorState, LoadingState, SeverityBadge, StatusBadge, Sidebar, Breadcrumb, DetailDrawer, ConfirmDialog, CodeViewer, CodeDiffViewer, ReportHeader and ExportButton.

For findings, always show evidence/source, analyzer and run status, confirmed vs suspected, CVE provenance, impact, recommended action and verification. Do not encode severity in color alone.

Potential agent skills (review license and pin trusted commit before using): UI/UX Pro Max, Anthropic frontend-design, Vercel web-design-guidelines and react-best-practices. They are design assistants, **not analyzers** and not installed by this repository commit.
