import { useEffect, useState } from 'react'
import { Link } from 'react-router'
import { isProcessing, label, listDocuments, percent, type DocumentSummary } from '../api/backend'
import { DocumentStatusBadge } from '../components/Badges'

/** All documents, newest first. Refreshes while any of them is still processing. */
export function DocumentsPage() {
  const [documents, setDocuments] = useState<DocumentSummary[] | null>(null)
  const [error, setError] = useState<string | null>(null)

  const anyProcessing = documents?.some((d) => isProcessing(d.status)) ?? false
  useEffect(() => {
    let active = true
    const load = () =>
      listDocuments()
        .then((result) => active && setDocuments(result))
        .catch((e: Error) => active && setError(e.message))
    load()
    const timer = anyProcessing ? setInterval(load, 3000) : undefined
    return () => {
      active = false
      if (timer) clearInterval(timer)
    }
  }, [anyProcessing])

  return (
    <section>
      <h1>Documents</h1>
      {error && <p className="error">{error}</p>}
      {documents === null ? (
        <p className="muted">Loading…</p>
      ) : documents.length === 0 ? (
        <div className="card">
          <p>
            No documents yet. <Link to="/upload">Upload one</Link> to get started.
          </p>
        </div>
      ) : (
        <div className="card">
          <table className="table">
            <thead>
              <tr>
                <th>Document</th>
                <th>Type</th>
                <th>Status</th>
                <th>Pages</th>
                <th>Components</th>
                <th>Text coverage</th>
                <th>Uploaded</th>
              </tr>
            </thead>
            <tbody>
              {documents.map((d) => (
                <tr key={d.id}>
                  <td>
                    <Link to={`/documents/${d.id}`}>{d.title ?? d.filename}</Link>
                    {d.title && <div className="muted">{d.filename}</div>}
                  </td>
                  <td>{label(d.documentType)}</td>
                  <td>
                    <DocumentStatusBadge status={d.status} />
                    {d.needsReviewCount > 0 && <div className="muted">{d.needsReviewCount} to review</div>}
                  </td>
                  <td>{d.pageCount ?? '—'}</td>
                  <td>{d.componentCount}</td>
                  <td>{percent(d.textCoverage)}</td>
                  <td>{new Date(d.createdAt).toLocaleString()}</td>
                </tr>
              ))}
            </tbody>
          </table>
        </div>
      )}
    </section>
  )
}
