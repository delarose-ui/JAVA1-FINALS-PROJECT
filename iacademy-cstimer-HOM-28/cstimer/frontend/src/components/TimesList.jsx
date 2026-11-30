import { formatSolve } from '../utils/timeFormat.js'

/**
 * The session's solves, newest first (HOM-26). Solves still waiting in the retry queue are shown on top with a
 * marker. Clicking a saved solve opens its detail dialog (HOM-45).
 */
export default function TimesList({ solves, total, pending, precision, hasMore, onLoadMore, onOpen }) {
  if (solves.length === 0 && pending.length === 0) {
    return <section className="times-list empty" aria-label="Times"><p className="hint">No solves yet. Hold Space to start.</p></section>
  }
  return (
    <section className="times-list" aria-label="Times">
      <ol reversed>
        {pending.map((item) => (
          <li key={item.clientId} className={`pending ${item.status}`}>
            <span className="index">…</span>
            <span className="time">{formatSolve(item.body, precision)}</span>
            <span className="badge" title={item.error || ''}>{item.status === 'rejected' ? 'not saved' : 'saving'}</span>
          </li>
        ))}
        {solves.map((solve, i) => (
          <li key={solve.id}>
            <span className="index">{total - i}</span>
            <button type="button" className="time link-button" onClick={() => onOpen(solve)}
              aria-label={`Solve ${total - i}: ${formatSolve(solve, precision)}. Open details`}>
              {formatSolve(solve, precision)}
            </button>
            {solve.comment && <span className="comment-mark" title={solve.comment} aria-label="Has a comment">✎</span>}
          </li>
        ))}
      </ol>
      {hasMore && <button type="button" className="secondary load-more" onClick={onLoadMore}>Load older solves</button>}
    </section>
  )
}
