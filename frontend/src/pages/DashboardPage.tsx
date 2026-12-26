import { useCallback, useEffect, useState } from 'react'
import { fetchHealth, fetchInfo, type HealthResponse, type InfoResponse } from '../api/backend'
import { StatusBadge } from '../components/StatusBadge'

const REFRESH_INTERVAL_MS = 10_000

interface CheckResult {
  health: HealthResponse
  info: InfoResponse | null
  checkedAt: Date
}

/** Calls the health and info endpoints together. */
async function checkBackend(): Promise<CheckResult> {
  const [health, info] = await Promise.all([fetchHealth(), fetchInfo()])
  return { health, info, checkedAt: new Date() }
}

/** Shows whether the backend is running, its health components and its app info. */
export function DashboardPage() {
  const [health, setHealth] = useState<HealthResponse | null>(null)
  const [info, setInfo] = useState<InfoResponse | null>(null)
  const [checkedAt, setCheckedAt] = useState<Date | null>(null)
  const [refreshing, setRefreshing] = useState(false)

  const applyResult = useCallback((result: CheckResult) => {
    setHealth(result.health)
    setInfo(result.info)
    setCheckedAt(result.checkedAt)
  }, [])

  // Check once on load, then every 10 seconds while the page is open.
  // `active` stops late responses from updating the page after it has been closed.
  useEffect(() => {
    let active = true
    const check = () => {
      checkBackend().then((result) => {
        if (active) applyResult(result)
      })
    }
    check()
    const timer = setInterval(check, REFRESH_INTERVAL_MS)
    return () => {
      active = false
      clearInterval(timer)
    }
  }, [applyResult])

  const refreshNow = async () => {
    setRefreshing(true)
    applyResult(await checkBackend())
    setRefreshing(false)
  }

  const components = Object.entries(health?.components ?? {})

  return (
    <section>
      <div className="page-header">
        <h1>Dashboard</h1>
        <button className="button" onClick={() => void refreshNow()} disabled={refreshing}>
          {refreshing ? 'Checking…' : 'Refresh now'}
        </button>
      </div>

      <div className="grid">
        <div className="card">
          <h2>Backend status</h2>
          {health ? (
            <>
              <div className="status-row">
                <StatusBadge status={health.status} />
                {health.status === 'UNREACHABLE' && (
                  <span className="muted">
                    Start the backend with <code>./mvnw spring-boot:run</code>
                  </span>
                )}
              </div>
              {components.length > 0 && (
                <table className="table">
                  <thead>
                    <tr>
                      <th>Component</th>
                      <th>Status</th>
                    </tr>
                  </thead>
                  <tbody>
                    {components.map(([name, component]) => (
                      <tr key={name}>
                        <td>{name}</td>
                        <td>
                          <StatusBadge status={component.status} />
                        </td>
                      </tr>
                    ))}
                  </tbody>
                </table>
              )}
              {health.groups && health.groups.length > 0 && (
                <p className="muted">Probe groups: {health.groups.join(', ')}</p>
              )}
            </>
          ) : (
            <p className="muted">Checking…</p>
          )}
        </div>

        <div className="card">
          <h2>Application</h2>
          {info?.app ? (
            <dl className="details">
              <dt>Name</dt>
              <dd>{info.app.name ?? '—'}</dd>
              <dt>Version</dt>
              <dd>{info.app.version ?? '—'}</dd>
              <dt>Description</dt>
              <dd>{info.app.description ?? '—'}</dd>
            </dl>
          ) : (
            <p className="muted">No application info available.</p>
          )}
        </div>
      </div>

      {checkedAt && (
        <p className="muted footnote">
          Last checked at {checkedAt.toLocaleTimeString()} · refreshes every{' '}
          {REFRESH_INTERVAL_MS / 1000} seconds
        </p>
      )}
    </section>
  )
}
