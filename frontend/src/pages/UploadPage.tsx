import { useEffect, useRef, useState, type DragEvent } from 'react'
import { Link } from 'react-router'
import { getDocumentSummary, isProcessing, percent, uploadDocument, type DocumentSummary } from '../api/backend'
import { DocumentStatusBadge } from '../components/Badges'

const POLL_INTERVAL_MS = 2_000

/** Drag-and-drop upload. Shows each uploaded file's status live until processing finishes. */
export function UploadPage() {
  const [uploads, setUploads] = useState<DocumentSummary[]>([])
  const [error, setError] = useState<string | null>(null)
  const [dragging, setDragging] = useState(false)
  const [busy, setBusy] = useState(false)
  const input = useRef<HTMLInputElement>(null)

  const upload = async (files: FileList | null) => {
    if (!files || files.length === 0) return
    setError(null)
    setBusy(true)
    for (const file of Array.from(files)) {
      try {
        const summary = await uploadDocument(file)
        setUploads((current) => [summary, ...current])
      } catch (e) {
        setError(`${file.name}: ${(e as Error).message}`)
      }
    }
    setBusy(false)
  }

  // While any upload is still processing, ask the backend for its latest status.
  const pendingIds = uploads.filter((u) => isProcessing(u.status)).map((u) => u.id).join(',')
  useEffect(() => {
    if (!pendingIds) return
    let active = true
    const timer = setInterval(() => {
      Promise.all(pendingIds.split(',').map((id) => getDocumentSummary(id).catch(() => null))).then((latest) => {
        if (!active) return
        setUploads((current) => current.map((u) => latest.find((l) => l?.id === u.id) ?? u))
      })
    }, POLL_INTERVAL_MS)
    return () => {
      active = false
      clearInterval(timer)
    }
  }, [pendingIds])

  const onDrop = (event: DragEvent) => {
    event.preventDefault()
    setDragging(false)
    void upload(event.dataTransfer.files)
  }

  return (
    <section>
      <h1>Upload</h1>
      <div
        className={`dropzone${dragging ? ' dragging' : ''}`}
        onDragOver={(event) => {
          event.preventDefault()
          setDragging(true)
        }}
        onDragLeave={() => setDragging(false)}
        onDrop={onDrop}
        onClick={() => input.current?.click()}
        role="button"
        tabIndex={0}
        onKeyDown={(event) => event.key === 'Enter' && input.current?.click()}
      >
        <strong>{busy ? 'Uploading…' : 'Drop PDF or Word (.docx) files here'}</strong>
        <span className="muted">or click to choose files · up to 20 MB each</span>
        <input
          ref={input}
          type="file"
          accept=".pdf,.docx"
          multiple
          hidden
          onChange={(event) => {
            void upload(event.target.files)
            event.target.value = ''
          }}
        />
      </div>
      {error && <p className="error">{error}</p>}
      <p className="muted">
        Try the two fictional samples in the repository&apos;s <code>samples/</code> folder.
      </p>

      {uploads.length > 0 && (
        <div className="card">
          <h2>This session&apos;s uploads</h2>
          <table className="table">
            <thead>
              <tr>
                <th>File</th>
                <th>Status</th>
                <th>Components</th>
                <th>Need review</th>
                <th>Text coverage</th>
              </tr>
            </thead>
            <tbody>
              {uploads.map((u) => (
                <tr key={u.id}>
                  <td>
                    <Link to={`/documents/${u.id}`}>{u.title ?? u.filename}</Link>
                  </td>
                  <td>
                    <DocumentStatusBadge status={u.status} />
                  </td>
                  <td>{u.componentCount}</td>
                  <td>{u.needsReviewCount}</td>
                  <td>{percent(u.textCoverage)}</td>
                </tr>
              ))}
            </tbody>
          </table>
          {uploads.some((u) => u.status === 'FAILED') && (
            <p className="error">{uploads.find((u) => u.status === 'FAILED')?.errorMessage}</p>
          )}
        </div>
      )}
    </section>
  )
}
