import { label, type ComponentType, type DocumentStatus, type ReviewStatus } from '../api/backend'

const DOCUMENT_TONE: Record<DocumentStatus, string> = {
  PENDING: 'neutral',
  PROCESSING: 'info',
  NEEDS_REVIEW: 'warn',
  COMPLETED: 'ok',
  FAILED: 'bad',
}

/** Status of a whole document. */
export function DocumentStatusBadge({ status }: { status: DocumentStatus }) {
  return <span className={`badge badge-${DOCUMENT_TONE[status]}`}>{label(status)}</span>
}

const REVIEW_TONE: Record<ReviewStatus, string> = {
  AUTO_ACCEPTED: 'neutral',
  NEEDS_REVIEW: 'warn',
  APPROVED: 'ok',
  CORRECTED: 'info',
}

/** Review state of one component. */
export function ReviewStatusBadge({ status }: { status: ReviewStatus }) {
  return <span className={`badge badge-${REVIEW_TONE[status]}`}>{label(status)}</span>
}

/** Component type, coloured by family so the eye can scan a document quickly. */
export function ComponentTypeBadge({ type }: { type: ComponentType }) {
  return <span className={`type type-${type.toLowerCase()}`}>{label(type)}</span>
}

/** Confidence as a small percentage, amber when below the review threshold. */
export function Confidence({ value, threshold = 0.6 }: { value: number; threshold?: number }) {
  return <span className={`confidence${value < threshold ? ' low' : ''}`}>{Math.round(value * 100)}%</span>
}
