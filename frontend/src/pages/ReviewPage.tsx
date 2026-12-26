import { useEffect, useState } from 'react'
import { Link } from 'react-router'
import {
  approveComponent,
  COMPONENT_TYPES,
  correctComponent,
  getReviewQueue,
  label,
  listDocuments,
  markDocumentReviewed,
  type ComponentType,
  type DocumentSummary,
  type ReviewItem,
} from '../api/backend'
import { ComponentTypeBadge, Confidence } from '../components/Badges'
import { ComponentContent } from '../components/ComponentCard'

/** Components the system was not sure about, and documents with warnings. Approve or correct each one. */
export function ReviewPage() {
  const [items, setItems] = useState<ReviewItem[] | null>(null)
  const [flagged, setFlagged] = useState<DocumentSummary[]>([])
  const [error, setError] = useState<string | null>(null)
  const [version, setVersion] = useState(0)

  useEffect(() => {
    let active = true
    Promise.all([getReviewQueue(), listDocuments()])
      .then(([queue, documents]) => {
        if (!active) return
        setItems(queue)
        setFlagged(documents.filter((d) => d.warnings.length > 0))
      })
      .catch((e: Error) => active && setError(e.message))
    return () => {
      active = false
    }
  }, [version])

  const reload = () => setVersion((v) => v + 1)

  return (
    <section>
      <h1>Review</h1>
      {error && <p className="error">{error}</p>}

      {flagged.length > 0 && (
        <div className="card warning-card">
          <h2>Documents with warnings</h2>
          {flagged.map((d) => (
            <div key={d.id} className="flagged">
              <div>
                <Link to={`/documents/${d.id}`}>{d.title ?? d.filename}</Link>
                <ul>
                  {d.warnings.map((w) => (
                    <li key={w}>{w}</li>
                  ))}
                </ul>
              </div>
              <button
                className="button secondary"
                disabled={d.needsReviewCount > 0}
                title={d.needsReviewCount > 0 ? 'Review its components first' : ''}
                onClick={() =>
                  markDocumentReviewed(d.id)
                    .then(reload)
                    .catch((e: Error) => setError(e.message))
                }
              >
                Mark document reviewed
              </button>
            </div>
          ))}
        </div>
      )}

      {items === null ? (
        <p className="muted">Loading…</p>
      ) : items.length === 0 ? (
        <div className="card">
          <p>Nothing to review. Every component is accepted.</p>
        </div>
      ) : (
        <>
          <p className="muted">{items.length} component(s) below the confidence threshold.</p>
          {items.map((item) => (
            <ReviewCard key={item.component.id} item={item} onDone={reload} onError={setError} />
          ))}
        </>
      )}
    </section>
  )
}

function ReviewCard({ item, onDone, onError }: { item: ReviewItem; onDone: () => void; onError: (m: string) => void }) {
  const { component } = item
  const [editing, setEditing] = useState(false)
  const [type, setType] = useState<ComponentType>(component.type)
  const [content, setContent] = useState(component.content)
  const [tags, setTags] = useState(component.tags.join(', '))
  const [contentError, setContentError] = useState('')

  const save = () => {
    if (!content.trim()) {
      setContentError('Content cannot be empty')
      return
    }
    const tagList = tags
      .split(',')
      .map((t) => t.trim())
      .filter(Boolean)
    correctComponent(component.id, { type, content: content.trim(), tags: tagList })
      .then(onDone)
      .catch((e: Error) => onError(e.message))
  }

  return (
    <div className="card review-card">
      <div className="component-meta">
        <ComponentTypeBadge type={component.type} />
        <Confidence value={component.confidence} />
        {component.page && <span className="muted">page {component.page}</span>}
        <span className="muted">
          in <Link to={`/documents/${item.documentId}`}>{item.documentTitle ?? 'document'}</Link>
          {item.sectionHeading && <> · {item.sectionHeading}</>}
        </span>
      </div>

      {editing ? (
        <div className="edit-form">
          <label>
            Type
            <select value={type} onChange={(e) => setType(e.target.value as ComponentType)}>
              {COMPONENT_TYPES.map((t) => (
                <option key={t} value={t}>
                  {label(t)}
                </option>
              ))}
            </select>
          </label>
          <label>
            Content
            <textarea
              rows={5}
              value={content}
              aria-describedby={`content-error-${component.id}`}
              onChange={(e) => {
                setContent(e.target.value)
                setContentError('')
              }}
            />
            <span id={`content-error-${component.id}`} className="field-error" aria-live="polite">
              {contentError}
            </span>
          </label>
          <label>
            Tags (comma separated)
            <input value={tags} onChange={(e) => setTags(e.target.value)} />
          </label>
          <div className="actions">
            <button className="button" onClick={save}>
              Save correction
            </button>
            <button className="button secondary" onClick={() => setEditing(false)}>
              Cancel
            </button>
          </div>
        </div>
      ) : (
        <>
          <ComponentContent component={component} />
          {component.tags.length > 0 && (
            <div className="tags">
              {component.tags.map((tag) => (
                <span key={tag} className="tag">
                  {tag}
                </span>
              ))}
            </div>
          )}
          <div className="actions">
            <button
              className="button"
              onClick={() =>
                approveComponent(component.id)
                  .then(onDone)
                  .catch((e: Error) => onError(e.message))
              }
            >
              Approve
            </button>
            <button className="button secondary" onClick={() => setEditing(true)}>
              Correct
            </button>
          </div>
        </>
      )}
    </div>
  )
}
