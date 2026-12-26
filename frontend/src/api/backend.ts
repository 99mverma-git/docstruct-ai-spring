// Small, typed functions for calling the Spring Boot backend.
// Every page goes through this file, so backend URLs live in one place.

export type HealthStatus = 'UP' | 'DOWN' | 'OUT_OF_SERVICE' | 'UNKNOWN' | 'UNREACHABLE'

export interface HealthComponent {
  status: HealthStatus
  details?: Record<string, unknown>
}

export interface HealthResponse {
  status: HealthStatus
  groups?: string[]
  components?: Record<string, HealthComponent>
}

export interface InfoResponse {
  app?: {
    name?: string
    description?: string
    version?: string
  }
}

/**
 * Reads /actuator/health. Spring Boot answers 503 with a JSON body when something is DOWN,
 * so the body is read for any status code. If the backend cannot be reached at all, the
 * result is UNREACHABLE instead of an error.
 */
export async function fetchHealth(): Promise<HealthResponse> {
  try {
    const response = await fetch('/actuator/health')
    if (response.headers.get('content-type')?.includes('json')) {
      return (await response.json()) as HealthResponse
    }
    return { status: 'UNREACHABLE' }
  } catch {
    return { status: 'UNREACHABLE' }
  }
}

/** Reads /actuator/info (application name, description and version). */
export async function fetchInfo(): Promise<InfoResponse | null> {
  try {
    const response = await fetch('/actuator/info')
    if (!response.ok) {
      return null
    }
    return (await response.json()) as InfoResponse
  } catch {
    return null
  }
}
