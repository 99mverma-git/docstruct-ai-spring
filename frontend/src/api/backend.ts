// Small, typed functions for calling the Spring Boot backend.
// Every page goes through this file, so backend URLs live in one place.

// ---------- Actuator ----------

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

// ---------- Domain types (mirror the Java records) ----------

export type DocumentStatus = 'PENDING' | 'PROCESSING' | 'NEEDS_REVIEW' | 'COMPLETED' | 'FAILED'
export type DocumentType = 'REGULATORY_CIRCULAR' | 'FUND_FACTSHEET' | 'ANNUAL_REPORT' | 'POLICY_DOCUMENT' | 'OTHER'
export type ReviewStatus = 'AUTO_ACCEPTED' | 'NEEDS_REVIEW' | 'APPROVED' | 'CORRECTED'

export const COMPONENT_TYPES = [
  'PARAGRAPH',
  'LIST',
  'TABLE',
  'NOTE',
  'DISCLAIMER',
  'DEFINITION',
  'RISK_STATEMENT',
  'REQUIREMENT',
] as const
export type ComponentType = (typeof COMPONENT_TYPES)[number]

export interface DocumentSummary {
  id: string
  filename: string
  sizeBytes: number
  status: DocumentStatus
  documentType: DocumentType | null
  title: string | null
  pageCount: number | null
  textCoverage: number | null
  componentCount: number
  needsReviewCount: number
  warnings: string[]
  errorMessage: string | null
  createdAt: string
  updatedAt: string
}

export interface ComponentView {
  id: string
  type: ComponentType
  content: string
  tableRows: string[][] | null
  page: number | null
  confidence: number
  tags: string[]
  reviewStatus: ReviewStatus
}

export interface SectionView {
  id: string
  level: number
  heading: string | null
  components: ComponentView[]
}

export interface StructuredDocument {
  schemaVersion: string
  documentId: string
  sourceFile: string
  status: DocumentStatus
  documentType: DocumentType | null
  title: string | null
  issuer: string | null
  date: string | null
  summary: string | null
  pageCount: number | null
  textCoverage: number | null
  extractor: string | null
  enrichmentMode: string | null
  sections: SectionView[]
}

export interface AuditEvent {
  id: string
  componentId: string | null
  action: string
  actor: string
  details: string | null
  createdAt: string
}

export interface ReviewItem {
  documentId: string
  documentTitle: string | null
  sectionHeading: string | null
  component: ComponentView
}

export interface SimilarComponent {
  componentId: string
  documentId: string
  documentTitle: string
  type: ComponentType
  content: string
  score: number
  method: 'embedding' | 'text'
}

export interface PipelineConfig {
  extractor: string
  enrichment: string
  similarSearch: string
  confidenceThreshold: number
  minTextCoverage: number
}

// ---------- Who is acting (sent as X-User for the audit trail) ----------

const USER_KEY = 'docstruct.user'

export function getUserName(): string {
  try {
    return localStorage.getItem(USER_KEY) || 'anonymous'
  } catch {
    return 'anonymous'
  }
}

export function setUserName(name: string) {
  try {
    localStorage.setItem(USER_KEY, name)
  } catch {
    // Storage can be unavailable (private mode); the name then lasts for this page only.
  }
}

// ---------- API calls ----------

/** Error with the backend's problem-detail message, e.g. "Unsupported file type 'txt'". */
export class ApiError extends Error {}

async function api<T>(path: string, init: RequestInit = {}): Promise<T> {
  const headers = new Headers(init.headers)
  headers.set('X-User', getUserName())
  const response = await fetch(path, { ...init, headers })
  if (!response.ok) {
    let message = `${response.status} ${response.statusText}`
    try {
      const problem = (await response.json()) as { detail?: string }
      if (problem.detail) message = problem.detail
    } catch {
      // Not JSON; keep the status text.
    }
    throw new ApiError(message)
  }
  if (response.status === 204) {
    return undefined as T
  }
  return (await response.json()) as T
}

export function uploadDocument(file: File): Promise<DocumentSummary> {
  const form = new FormData()
  form.append('file', file)
  return api('/api/documents', { method: 'POST', body: form })
}

export const listDocuments = () => api<DocumentSummary[]>('/api/documents')
export const getDocument = (id: string) => api<StructuredDocument>(`/api/documents/${id}`)
export const getDocumentSummary = (id: string) => api<DocumentSummary>(`/api/documents/${id}/summary`)
export const getAuditTrail = (id: string) => api<AuditEvent[]>(`/api/documents/${id}/audit`)
export const reprocessDocument = (id: string) => api<DocumentSummary>(`/api/documents/${id}/reprocess`, { method: 'POST' })
export const markDocumentReviewed = (id: string) => api<DocumentSummary>(`/api/documents/${id}/mark-reviewed`, { method: 'POST' })
export const deleteDocument = (id: string) => api<void>(`/api/documents/${id}`, { method: 'DELETE' })
export const exportUrl = (id: string, format: 'json' | 'xml') => `/api/documents/${id}/export?format=${format}`

export const getReviewQueue = () => api<ReviewItem[]>('/api/review')
export const approveComponent = (id: string) => api<ComponentView>(`/api/components/${id}/approve`, { method: 'POST' })
export const correctComponent = (id: string, correction: { type: ComponentType; content: string; tags: string[] }) =>
  api<ComponentView>(`/api/components/${id}`, {
    method: 'PUT',
    headers: { 'Content-Type': 'application/json' },
    body: JSON.stringify(correction),
  })
export const getSimilarComponents = (id: string) => api<SimilarComponent[]>(`/api/components/${id}/similar`)

export async function getPipelineConfig(): Promise<PipelineConfig | null> {
  try {
    return await api<PipelineConfig>('/api/system/config')
  } catch {
    return null
  }
}

// ---------- Display helpers ----------

export const label = (value: string | null | undefined) =>
  value ? value.toLowerCase().replaceAll('_', ' ').replace(/^\w/, (c) => c.toUpperCase()) : '—'

export const percent = (value: number | null | undefined) =>
  value === null || value === undefined ? '—' : `${(value * 100).toFixed(1)}%`

export const isProcessing = (status: DocumentStatus) => status === 'PENDING' || status === 'PROCESSING'
