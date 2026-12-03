import { DashboardPage } from '../pages/dashboard/DashboardPage'
import { Icon, type IconName } from '../shared/components/Icon'
import { useState } from 'react'

type NavigationEntry = { label: string; icon: IconName; href: string; available: boolean }
const navigation: NavigationEntry[] = [
  { label: 'Overview', icon: 'grid', href: '#overview', available: true },
  { label: 'Code Analysis', icon: 'scan', href: '#roadmap', available: false },
  { label: 'Security Center', icon: 'shield', href: '#roadmap', available: false },
  { label: 'Dependency Explorer', icon: 'layers', href: '#roadmap', available: false },
  { label: 'Reports', icon: 'file', href: '#roadmap', available: false },
]

export function App() {
  const [menuOpen, setMenuOpen] = useState(false)
  return (
    <div className="shell">
      <a className="skip-link" href="#main">Skip to content</a>
      <aside className={'sidebar' + (menuOpen ? ' sidebar--open' : '')} aria-label="Main navigation">
        <a className="brand" href="#overview" onClick={() => setMenuOpen(false)}>
          <span className="brand-mark"><Icon name="layers" size={22} /></span>
          <span><strong>ATLAS<span className="brand-dot">.</span></strong><small>CODE INTELLIGENCE</small></span>
        </a>
        <div className="sidebar-label">WORKSPACE</div>
        <nav className="nav-list">
          {navigation.map((item) => (
            <a key={item.label} href={item.href}
              className={'nav-item' + (item.available ? ' nav-item--active' : '')}
              aria-current={item.available ? 'page' : undefined}
              onClick={() => setMenuOpen(false)}>
              <Icon name={item.icon} size={18} />
              <span>{item.label}</span>
              {!item.available && <small title="Planned for a later phase">Soon</small>}
            </a>
          ))}
        </nav>
        <div className="sidebar-label sidebar-label--second">DEVELOPMENT</div>
        <nav className="nav-list">
          <a className="nav-item" href="https://github.com/Anonymousqtk/enterprise_ai_code_analyzer"
            target="_blank" rel="noopener noreferrer"><Icon name="git" size={18} /> Repository <Icon name="external" size={13} /></a>
          <a className="nav-item"
            href="https://github.com/Anonymousqtk/enterprise_ai_code_analyzer/tree/feat/v4-enterprise-foundation/p00"
            target="_blank" rel="noopener noreferrer">
            <Icon name="settings" size={18} /> P00 Control Center
          </a>
        </nav>
        <div className="sidebar-footer">
          <div className="sidebar-orb" aria-hidden="true" />
          <div><strong>Foundation release</strong><small>Phase P01 · v0.1.0</small></div>
        </div>
      </aside>
      <div className="workspace">
        <header className="topbar">
          <button className="menu-toggle" type="button" onClick={() => setMenuOpen((value) => !value)}
            aria-label="Toggle navigation" aria-expanded={menuOpen}>☰</button>
          <div className="breadcrumbs"><span>Workspace</span><Icon name="chevron" size={13} /><strong>Application Overview</strong></div>
          <div className="topbar-right">
            <span className="phase-chip">P01 FOUNDATION</span>
            <span className="user-avatar" aria-label="Public preview without authentication">P1</span>
          </div>
        </header>
        <DashboardPage />
      </div>
    </div>
  )
}
