import { usePlatformStatus } from '../../features/platform/hooks/usePlatformStatus'
import { Icon } from '../../shared/components/Icon'
import { StatusPill } from '../../shared/components/StatusPill'

const modules = [
  { no: '01', name: 'Application foundation', detail: 'Core API, web shell and CI', phase: 'P01', ready: true },
  { no: '02', name: 'Identity & authentication', detail: 'OIDC, signed JWT and server sessions; IdP configuration required', phase: 'P02', ready: true },
  { no: '03', name: 'Resource authorization', detail: 'PostgreSQL scoped RBAC and role matrix', phase: 'P06', ready: true },
  { no: '04', name: 'Database catalogs', detail: 'PostgreSQL catalog types, items and audited changes', phase: 'P06', ready: true },
  { no: '05', name: 'Project lifecycle', detail: 'Organization and project management', phase: 'P06', ready: false },
  { no: '06', name: 'Universal source intake', detail: 'ZIP, single file, GitHub and snippets', phase: 'P06', ready: false },
  { no: '07', name: 'Analyzer intelligence', detail: 'Language discovery and plugin engine', phase: 'P07–P17', ready: false },
  { no: '08', name: 'Remediation & reporting', detail: 'Verified recommendations and exports', phase: 'P18–P23', ready: false },
] as const

export function DashboardPage() {
  const { result, refresh } = usePlatformStatus()
  const online = result.kind === 'online'
  const waiting = result.kind === 'loading'
  const observed = online
    ? new Date(result.data.observedAt).toLocaleString('vi-VN', { dateStyle: 'medium', timeStyle: 'short' })
    : 'No successful response yet'

  return (
    <main id="main" className="dashboard">
      <section className="page-heading" id="overview">
        <div><div className="eyebrow"><span className="eyebrow-line" /> PLATFORM WORKSPACE</div>
          <h1>Application <span>Overview</span></h1>
          <p>Build the foundation. Understand the system. Ship with evidence.</p>
        </div>
        <button type="button" className="refresh-button" onClick={refresh} disabled={waiting}>
          <Icon name="refresh" size={16} /> {waiting ? 'Connecting…' : 'Refresh status'}
        </button>
      </section>

      <section className="hero-banner" aria-labelledby="banner-title">
        <div className="hero-content">
          <div className="hero-tag"><span className="pulse-dot" /> FOUNDATION MILESTONE</div>
          <h2 id="banner-title">Intelligence starts<br />with a <em>solid foundation.</em></h2>
          <p>The real platform API and dashboard are the first verified building blocks. Advanced analysis, vulnerabilities and AI integrations will follow in distinct phases.</p>
          <a href="#roadmap" className="hero-link">Explore roadmap <Icon name="arrow" size={16} /></a>
        </div>
        <div className="hero-visual" aria-hidden="true">
          <div className="orb-ring orb-ring--outer" />
          <div className="orb-ring orb-ring--middle" />
          <div className="orb-ring orb-ring--inner" />
          <div className="orb-core"><Icon name="layers" size={45} /></div>
          <span className="orb-label orb-label--one">API / ONLINE</span>
          <span className="orb-label orb-label--two">P06</span>
          <span className="orb-label orb-label--three">BUILD / READY</span>
        </div>
      </section>

      <section aria-label="Verified platform status" className="status-grid">
        <article className="metric-card">
          <div className="metric-top"><span>Backend connection</span><span className="metric-icon metric-icon--mint"><Icon name="activity" /></span></div>
          <div className="metric-value">{waiting ? 'Checking' : online ? 'Connected' : 'Offline'}</div>
          <div className="metric-bottom"><StatusPill tone={waiting ? 'neutral' : online ? 'success' : 'warning'}>{waiting ? 'Checking' : online ? 'Live API response' : 'Unavailable'}</StatusPill></div>
        </article>
        <article className="metric-card">
          <div className="metric-top"><span>Platform phase</span><span className="metric-icon metric-icon--blue"><Icon name="layers" /></span></div>
          <div className="metric-value">P06</div>
          <div className="metric-bottom"><span>Application foundation</span></div>
        </article>
        <article className="metric-card">
          <div className="metric-top"><span>Runtime version</span><span className="metric-icon metric-icon--amber"><Icon name="terminal" /></span></div>
          <div className="metric-value">{online ? result.data.version : '—'}</div>
          <div className="metric-bottom"><span>{online ? 'Reported by backend' : 'Awaiting backend'}</span></div>
        </article>
        <article className="metric-card">
          <div className="metric-top"><span>Production readiness</span><span className="metric-icon metric-icon--slate"><Icon name="shield" /></span></div>
          <div className="metric-value">Not ready</div>
          <div className="metric-bottom"><StatusPill tone="warning">Security phases pending</StatusPill></div>
        </article>
      </section>

      <div className="main-columns">
        <section className="panel status-panel" aria-labelledby="connect-title">
          <header className="panel-heading"><div><div className="micro-label">LIVE CONNECTION</div><h2 id="connect-title">System diagnostics</h2></div><Icon name="activity" size={19} /></header>
          <div className="system-state">
            <span className={'system-indicator' + (online ? ' system-indicator--online' : '')} aria-hidden="true" />
            <div><strong>{waiting ? 'Connecting to Spring Boot' : online ? 'API is responding' : 'Backend is unreachable'}</strong>
              <small>{online ? 'Validated JSON response from /api/v1/platform/status' : 'Start the local backend or check the proxy configuration'}</small>
            </div>
            <StatusPill tone={online ? 'success' : waiting ? 'neutral' : 'warning'}>{online ? 'Online' : waiting ? 'Loading' : 'Offline'}</StatusPill>
          </div>
          <dl className="detail-list">
            <div><dt>Endpoint</dt><dd><code>/api/v1/platform/status</code></dd></div>
            <div><dt>Observed at</dt><dd>{observed}</dd></div>
            <div><dt>Environment</dt><dd>{online ? result.data.environment : 'Unavailable'}</dd></div>
            <div><dt>Verification</dt><dd>{online ? 'Runtime response validated' : 'Not verified'}</dd></div>
          </dl>
          {result.kind === 'offline' && <p className="error-detail" role="alert">{result.message}</p>}
        </section>

        <section className="panel next-panel" aria-labelledby="next-title">
          <header className="panel-heading"><div><div className="micro-label">DELIVERY STATUS</div><h2 id="next-title">What this milestone delivers</h2></div><Icon name="check" size={19} /></header>
          <div className="milestone-list">
            <div className="milestone-row"><span className="milestone-check"><Icon name="check" size={15} /></span><div><strong>Versioned platform endpoint</strong><small>Typed DTO, health check and tests</small></div></div>
            <div className="milestone-row"><span className="milestone-check"><Icon name="check" size={15} /></span><div><strong>Reusable frontend foundation</strong><small>React, TypeScript and modular UI elements</small></div></div>
            <div className="milestone-row"><span className="milestone-check"><Icon name="check" size={15} /></span><div><strong>Continuous verification</strong><small>Backend/frontend build and test workflows</small></div></div>
          </div>
          <div className="scope-note"><Icon name="shield" size={17}/><span>Authorization, user management, source scans and risk findings remain <strong>unimplemented</strong> in P02.</span></div>
        </section>
      </div>

      <section id="roadmap" className="roadmap-section" aria-labelledby="roadmap-title">
        <div className="section-title"><div><div className="micro-label">ENGINEERING ROADMAP</div><h2 id="roadmap-title">Platform capability map</h2><p>Every module is labeled by implementation phase. No simulated scan results or vulnerability counts.</p></div><a href="https://github.com/Anonymousqtk/enterprise_ai_code_analyzer/tree/feat/v4-enterprise-foundation/docs/roadmap" target="_blank" rel="noopener noreferrer">Full roadmap <Icon name="external" size={14} /></a></div>
        <div className="module-list">
          {modules.map((item) => (
            <article className="module-row" key={item.no}>
              <div className="module-number">{item.no}</div>
              <div className="module-info"><strong>{item.name}</strong><small>{item.detail}</small></div>
              <span className="module-phase">{item.phase}</span>
              <StatusPill tone={item.ready ? 'success' : 'neutral'}>{item.ready ? 'Foundation' : 'Planned'}</StatusPill>
              <Icon name="chevron" size={16} />
            </article>
          ))}
        </div>
      </section>
      <footer className="dashboard-footer"><span>ATLAS · Code Intelligence Platform</span><span>Phase P06 · No real code scans yet</span></footer>
    </main>
  )
}
