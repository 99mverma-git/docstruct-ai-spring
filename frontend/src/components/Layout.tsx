import { useState } from 'react'
import { NavLink, Outlet } from 'react-router'
import { getUserName, setUserName } from '../api/backend'

const NAV_ITEMS = [
  { to: '/', label: 'Dashboard' },
  { to: '/upload', label: 'Upload' },
  { to: '/documents', label: 'Documents' },
  { to: '/review', label: 'Review' },
]

/** Page frame: sidebar navigation and "your name" on the left, the current page on the right. */
export function Layout() {
  const [name, setName] = useState(getUserName())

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
              {item.label}
            </NavLink>
          ))}
        </nav>
        <label className="user-field">
          <span>Your name (for the audit trail)</span>
          <input
            value={name}
            onChange={(event) => {
              setName(event.target.value)
              setUserName(event.target.value.trim() || 'anonymous')
            }}
          />
        </label>
      </aside>
      <main className="content">
        <Outlet />
      </main>
    </div>
  )
}
