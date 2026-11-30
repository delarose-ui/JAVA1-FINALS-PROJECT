import { useState } from 'react'
import Modal from './Modal.jsx'
import { formatSolve } from '../utils/timeFormat.js'

/** Details of one solve with comment, penalty and delete (HOM-45). */
export default function SolveDetailDialog({ solve, number, precision, onUpdate, onDelete, onClose }) {
  const [comment, setComment] = useState(solve.comment || '')
  const [error, setError] = useState(null)
  const [busy, setBusy] = useState(false)
  const [confirmDelete, setConfirmDelete] = useState(false)

  async function run(action) {
    setBusy(true)
    setError(null)
    try {
      await action()
    } catch (e) {
      setError(e.fieldErrors?.comment ? `Comment ${e.fieldErrors.comment}` : e.message)
    } finally {
      setBusy(false)
    }
  }

  const saveComment = (event) => {
    event.preventDefault()
    run(() => onUpdate(solve.id, { comment: comment.trim() === '' ? null : comment }))
  }

  return (
    <Modal title={`Solve ${number}`} onClose={onClose}>
      <p className="detail-time">{formatSolve(solve, precision)}</p>
      <dl className="detail-list">
        <dt>Scramble</dt><dd className="mono">{solve.scramble}</dd>
        <dt>Date</dt><dd>{new Date(solve.solvedAt).toLocaleString()}</dd>
      </dl>
      <div className="button-row" role="group" aria-label="Penalty">
        <button type="button" disabled={busy} aria-pressed={solve.penalty === 'NONE'} onClick={() => run(() => onUpdate(solve.id, { penalty: 'NONE' }))}>No penalty</button>
        <button type="button" disabled={busy} aria-pressed={solve.penalty === 'PLUS_TWO'} onClick={() => run(() => onUpdate(solve.id, { penalty: 'PLUS_TWO' }))}>+2</button>
        <button type="button" disabled={busy} aria-pressed={solve.penalty === 'DNF'} onClick={() => run(() => onUpdate(solve.id, { penalty: 'DNF' }))}>DNF</button>
      </div>
      <form onSubmit={saveComment} className="stack">
        <label htmlFor="solve-comment">Comment</label>
        <textarea id="solve-comment" rows={3} maxLength={255} value={comment} onChange={(e) => setComment(e.target.value)} />
        <button type="submit" disabled={busy || comment === (solve.comment || '')}>Save comment</button>
      </form>
      {error && <p className="form-error" role="alert">{error}</p>}
      <div className="button-row end">
        {confirmDelete ? (
          <>
            <span>Delete this solve?</span>
            <button type="button" className="danger" disabled={busy} onClick={() => run(async () => { await onDelete(solve.id); onClose() })}>Yes, delete</button>
            <button type="button" className="secondary" onClick={() => setConfirmDelete(false)}>Keep</button>
          </>
        ) : (
          <>
            <button type="button" className="danger" onClick={() => setConfirmDelete(true)}>Delete</button>
            <button type="button" className="secondary" onClick={onClose}>Close</button>
          </>
        )}
      </div>
    </Modal>
  )
}
