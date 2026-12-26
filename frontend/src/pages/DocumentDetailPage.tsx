import { useCallback, useEffect, useState } from 'react'
import { Link, useNavigate, useParams } from 'react-router'
import {
  deleteDocument,
  exportUrl,
  getAuditTrail,
  getDocument,
  getDocumentSummary,
  isProcessing,
  label,
  percent,
  reprocessDocument,
  type AuditEvent,
  type DocumentSummary,
  type StructuredDocument,
} from '../api/backend'
import { DocumentStatusBadge } from '../components/Badges'
import { ComponentCard } from '../components/ComponentCard'

interface Loaded {
  document: StructuredDocument
  summary: DocumentSummary
  audit: AuditEvent[]
}

async function loadAll(id: string): Promise<Loaded> {
  const [document, summary, audit] = await Promise.all([getDocument(id), getDocumentSummary(id), getAuditTrail(id)])
  return { document, summary, audit }
}

/** One document: metadata, warnings, the section/component tree, export buttons and the audit trail. */
export function DocumentDetailPage() {
  const { id = '' } = useParams()
  const navigate = useNavigate()
  const [data, setData] = useState<Loaded | null>(null)
  const [error, setError] = useState<string | null>(null)

  const apply = useCallback((loaded: Loaded) => setData(loaded), [])

  const processing = data ? isProcessing(data.summary.status) : false
  useEffect(() => {
    let active = true
    const load = () =>
      loadAll(id)
        .then((loaded) => active && apply(loaded))
        .catch((e: Error) => active && setError(e.message))
    load()
    const timer = processing ? setInterval(load, 2000) : undefined
    return () => {
      active = false
      if (timer) clearInterval(timer)
    }
  }, [id, processing, apply])

  if (error) return <p className="error">{error}</p>
  if (!data) return <p className="muted">Loading…</p>

  const { document, summary, audit } = data
  const componentCount = document.sections.reduce((n, s) => n + s.components.length, 0)

  return (
    <section>
      <div className="page-header">
        <div>
          <Link to="/documents" className="muted">
            ← Documents
          </Link>
          <h1>{document.title ?? document.sourceFile}</h1>
        </div>
        <div className="actions">
          <a className="button secondary" href={exportUrl(id, 'json')}>
            Export JSON
          </a>
          <a className="button secondary" href={exportUrl(id, 'xml')}>
            Export XML
          </a>
          <button
            className="button secondary"
            onClick={() => reprocessDocument(id).then(() => loadAll(id).then(apply))}
            disabled={processing}
          >
            Reprocess
          </button>
          <button
            className="button danger"
            onClick={() => {
              if (window.confirm('Delete this document and its results? This cannot be undone.')) {
                void deleteDocument(id).then(() => navigate('/documents'))
              }
            }}
          >
            Delete
          </button>
        </div>
      </div>

      <div className="grid">
        <div className="card">
          <h2>Document</h2>
          <dl className="details">
            <dt>Status</dt>
            <dd>
              <DocumentStatusBadge status={summary.status} />
            </dd>
            <dt>Type</dt>
            <dd>{label(document.documentType)}</dd>
            <dt>Issuer</dt>
            <dd>{document.issuer ?? '—'}</dd>
            <dt>Date</dt>
            <dd>{document.date ?? '—'}</dd>
            <dt>Source file</dt>
            <dd>{document.sourceFile}</dd>
            <dt>Pages</dt>
            <dd>{document.pageCount ?? '—'}</dd>
          </dl>
        </div>
        <div className="card">
          <h2>Processing</h2>
          <dl className="details">
            <dt>Sections</dt>
            <dd>{document.sections.length}</dd>
            <dt>Components</dt>
            <dd>
              {componentCount} ({summary.needsReviewCount} to review)
            </dd>
            <dt>Text coverage</dt>
            <dd>{percent(document.textCoverage)}</dd>
            <dt>Extractor</dt>
            <dd>{document.extractor ?? '—'}</dd>
            <dt>Enrichment</dt>
            <dd>{document.enrichmentMode ?? '—'}</dd>
          </dl>
        </div>
      </div>

      {summary.status === 'FAILED' && <p className="error">Processing failed: {summary.errorMessage}</p>}
      {processing && <p className="muted">Processing… this page updates by itself.</p>}
      {summary.warnings.length > 0 && (
        <div className="card warning-card">
          <h2>Needs a reviewer&apos;s attention</h2>
          <ul>
            {summary.warnings.map((warning) => (
              <li key={warning}>{warning}</li>
            ))}
          </ul>
          <Link to="/review">Go to review</Link>
        </div>
      )}

      {document.summary && (
        <div className="card">
          <h2>Summary</h2>
          <p className="content-text">{document.summary}</p>
        </div>
      )}

      <h2 className="section-title">Structure</h2>
      {document.sections.map((section) => (
        <div key={section.id} className="doc-section" style={{ marginLeft: Math.max(0, section.level - 1) * 24 }}>
          <div className="doc-section-heading">
            {section.heading ?? <span className="muted">Before the first heading</span>}
            {section.level > 0 && <span className="muted"> · level {section.level}</span>}
          </div>
          {section.components.map((component) => (
            <ComponentCard key={component.id} component={component} />
          ))}
        </div>
      ))}

      <h2 className="section-title">Audit trail</h2>
      <div className="card">
        <table className="table">
          <thead>
            <tr>
              <th>When</th>
              <th>Who</th>
              <th>Action</th>
              <th>Details</th>
            </tr>
          </thead>
          <tbody>
            {audit.map((event) => (
              <tr key={event.id}>
                <td className="nowrap">{new Date(event.createdAt).toLocaleString()}</td>
                <td>{event.actor}</td>
                <td>{label(event.action)}</td>
                <td>{event.details}</td>
              </tr>
            ))}
          </tbody>
        </table>
      </div>
    </section>
  )
}
