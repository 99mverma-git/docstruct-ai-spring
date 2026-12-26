import { useState } from 'react'
import { getSimilarComponents, type ComponentView, type SimilarComponent } from '../api/backend'
import { ComponentTypeBadge, Confidence, ReviewStatusBadge } from './Badges'

/** One structured component: type, confidence, review state, tags, content, and similar components on demand. */
export function ComponentCard({ component }: { component: ComponentView }) {
  const [similar, setSimilar] = useState<SimilarComponent[] | null>(null)
  const [loading, setLoading] = useState(false)

  const findSimilar = async () => {
    setLoading(true)
    try {
      setSimilar(await getSimilarComponents(component.id))
    } catch {
      setSimilar([])
    }
    setLoading(false)
  }

  return (
    <div className={`component${component.reviewStatus === 'NEEDS_REVIEW' ? ' needs-review' : ''}`}>
      <div className="component-meta">
        <ComponentTypeBadge type={component.type} />
        <Confidence value={component.confidence} />
        <ReviewStatusBadge status={component.reviewStatus} />
        {component.page && <span className="muted">page {component.page}</span>}
        <button className="link-button" onClick={() => void findSimilar()} disabled={loading}>
          {loading ? 'Searching…' : 'Find similar'}
        </button>
      </div>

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

      {similar && (
        <div className="similar">
          {similar.length === 0 ? (
            <span className="muted">No similar components in other documents.</span>
          ) : (
            similar.map((match) => (
              <div key={match.componentId} className="similar-item">
                <span className="muted">
                  {Math.round(match.score * 100)}% ({match.method}) · {match.documentTitle}
                </span>
                <div>{match.content}</div>
              </div>
            ))
          )}
        </div>
      )}
    </div>
  )
}

/** Renders a table as a real table, a list as bullet points, anything else as text. */
export function ComponentContent({ component }: { component: ComponentView }) {
  if (component.tableRows && component.tableRows.length > 0) {
    const [header, ...rows] = component.tableRows
    return (
      <table className="table content-table">
        <thead>
          <tr>
            {header.map((cell, i) => (
              <th key={i}>{cell}</th>
            ))}
          </tr>
        </thead>
        <tbody>
          {rows.map((row, r) => (
            <tr key={r}>
              {row.map((cell, c) => (
                <td key={c}>{cell}</td>
              ))}
            </tr>
          ))}
        </tbody>
      </table>
    )
  }
  if (component.type === 'LIST') {
    return (
      <ul className="content-list">
        {component.content.split('\n').map((item, i) => (
          <li key={i}>{item}</li>
        ))}
      </ul>
    )
  }
  return <p className="content-text">{component.content}</p>
}
