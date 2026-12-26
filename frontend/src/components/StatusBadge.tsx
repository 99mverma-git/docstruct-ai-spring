import type { HealthStatus } from '../api/backend'

const LABELS: Record<HealthStatus, string> = {
  UP: 'Up',
  DOWN: 'Down',
  OUT_OF_SERVICE: 'Out of service',
  UNKNOWN: 'Unknown',
  UNREACHABLE: 'Not reachable',
}

/** Coloured pill showing a health status: green for UP, red for DOWN or unreachable. */
export function StatusBadge({ status }: { status: HealthStatus }) {
  const tone = status === 'UP' ? 'ok' : status === 'UNKNOWN' ? 'neutral' : 'bad'
  return <span className={`badge badge-${tone}`}>{LABELS[status] ?? status}</span>
}
