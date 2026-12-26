import { NavLink, Outlet } from 'react-router'

interface NavItem {
  to: string
  label: string
  step?: number
}

// Pages that are not built yet show the roadmap step that will add them.
const NAV_ITEMS: NavItem[] = [
  { to: '/', label: 'Dashboard' },
  { to: '/upload', label: 'Upload', step: 3 },
  { to: '/documents', label: 'Documents', step: 5 },
  { to: '/review', label: 'Review', step: 7 },
]

/** Page frame: sidebar navigation on the left, the current page on the right. */
export function Layout() {
  return (
    <div className="layout">
      <aside className="sidebar">
        <div className="brand">
          <span className="brand-mark">DS</span>
          <div>
            <div className="brand-name">DocStruct AI</div>
            <div className="brand-tagline">Unstructured to structured</div>
          </div>
        </div>
        <nav>
          {NAV_ITEMS.map((item) => (
            <NavLink
              key={item.to}
              to={item.to}
              end={item.to === '/'}
              className={({ isActive }) => `nav-link${isActive ? ' active' : ''}`}
            >
              <span>{item.label}</span>
              {item.step && <span className="nav-step">Step {item.step}</span>}
            </NavLink>
          ))}
        </nav>
      </aside>
      <main className="content">
        <Outlet />
      </main>
    </div>
  )
}
