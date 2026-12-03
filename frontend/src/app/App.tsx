import { DashboardPage } from '../pages/dashboard/DashboardPage'
import { Icon, type IconName } from '../shared/components/Icon'
import { useEffect, useState } from 'react'
import { IdentityPage } from '../pages/identity/IdentityPage'
import { RolePermissionPage } from '../pages/iam/RolePermissionPage'
import { CatalogPage } from '../pages/catalog/CatalogPage'
import { ProjectsPage } from '../pages/projects/ProjectsPage'
import { NewAnalysisPage } from '../pages/analysis/NewAnalysisPage'
import { SourceExplorerPage } from '../pages/explorer/SourceExplorerPage'
import { PluginCenterPage } from '../pages/plugins/PluginCenterPage'
import { PolicyCenterPage } from '../pages/policy/PolicyCenterPage'
import { JavaAnalysisPage } from '../pages/javaanalysis/JavaAnalysisPage'

type Page = 'overview' | 'identity' | 'access' | 'catalog' | 'projects' | 'analysis' | 'explorer' | 'plugins' | 'policies' | 'javaanalysis'

// Resolve the URL consistently for first load, sidebar clicks and browser back/forward.
export function pageFromHash(hash: string): Page {
  if (hash === '#identity') return 'identity'
  if (hash === '#access') return 'access'
  if (hash === '#catalog') return 'catalog'
  if (hash === '#projects') return 'projects'
  if (hash === '#analysis') return 'analysis'
  if (hash === '#explorer') return 'explorer'
  if (hash === '#plugins') return 'plugins'
  if (hash === '#policies') return 'policies'
  if (hash === '#java-analysis') return 'javaanalysis'
  return 'overview'
}

type NavigationEntry = { label: string; icon: IconName; href: string; available: boolean }
const navigation: NavigationEntry[] = [
  { label: 'Overview', icon: 'grid', href: '#overview', available: true },
  { label: 'Identity & Login', icon: 'shield', href: '#identity', available: true },
  { label: 'Role & Permissions', icon: 'database', href: '#access', available: true },
  { label: 'Catalog Management', icon: 'layers', href: '#catalog', available: true },
  { label: 'Projects', icon: 'layers', href: '#projects', available: true },
  { label: 'Code Analysis', icon: 'scan', href: '#analysis', available: true },
  { label: 'Source Explorer', icon: 'layers', href: '#explorer', available: true },
  { label: 'Plugin Center', icon: 'settings', href: '#plugins', available: true },
  { label: 'Rule & Policy Center', icon: 'layers', href: '#policies', available: true },
  { label: 'Java Analysis', icon: 'scan', href: '#java-analysis', available: true },
  { label: 'Security Center', icon: 'shield', href: '#roadmap', available: false },
  { label: 'Dependency Explorer', icon: 'layers', href: '#roadmap', available: false },
  { label: 'Reports', icon: 'file', href: '#roadmap', available: false },
]

export function App() {
  const [menuOpen, setMenuOpen] = useState(false)
  const [currentPage, setCurrentPage] = useState<Page>(() => pageFromHash(window.location.hash))
  useEffect(() => {
    const update = () => setCurrentPage(pageFromHash(window.location.hash))
    window.addEventListener('hashchange', update)
    return () => window.removeEventListener('hashchange', update)
  }, [])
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
              className={'nav-item' + (item.href === '#' + currentPage || (item.href === '#overview' && currentPage === 'overview') ? ' nav-item--active' : '')}
              aria-current={(item.href === '#' + currentPage || (item.href === '#overview' && currentPage === 'overview')) ? 'page' : undefined}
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
          <div><strong>Foundation release</strong><small>Phase P10 · v0.10.0</small></div>
        </div>
      </aside>
      <div className="workspace">
        <header className="topbar">
          <button className="menu-toggle" type="button" onClick={() => setMenuOpen((value) => !value)}
            aria-label="Toggle navigation" aria-expanded={menuOpen}>☰</button>
          <div className="breadcrumbs"><span>Workspace</span><Icon name="chevron" size={13} /><strong>{currentPage === 'identity' ? 'Identity & Authentication' : currentPage === 'access' ? 'Role & Permissions' : currentPage === 'catalog' ? 'Catalog Management' : currentPage === 'projects' ? 'Projects' : currentPage === 'analysis' ? 'New Analysis' : currentPage === 'explorer' ? 'Source Explorer' : currentPage === 'plugins' ? 'Plugin Center' : currentPage === 'policies' ? 'Rule & Policy Center' : currentPage === 'javaanalysis' ? 'Java Analysis' : 'Application Overview'}</strong></div>
          <div className="topbar-right">
            <span className="phase-chip">P10 JAVA ANALYSIS</span>
            <span className="user-avatar" aria-label="Public preview without authentication">P1</span>
          </div>
        </header>
        {currentPage === 'identity' ? <IdentityPage /> : currentPage === 'access' ? <RolePermissionPage /> : currentPage === 'catalog' ? <CatalogPage /> : currentPage === 'projects' ? <ProjectsPage /> : currentPage === 'analysis' ? <NewAnalysisPage /> : currentPage === 'explorer' ? <SourceExplorerPage /> : currentPage === 'plugins' ? <PluginCenterPage /> : currentPage === 'policies' ? <PolicyCenterPage /> : currentPage === 'javaanalysis' ? <JavaAnalysisPage /> : <DashboardPage />}
      </div>
    </div>
  )
}
