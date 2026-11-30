import { useRef, useState } from 'react'
import Modal from './Modal.jsx'

/**
 * Session dropdown with New, Rename, Delete and Reset (HOM-31). Server errors (duplicate name, last session) are
 * shown inside the dialog that caused them.
 */
export default function SessionSelector({ sessions, activeId, onSwitch, onCreate, onRename, onDelete, onReset, onDialog }) {
  const [dialog, setDialogState] = useState(null) // 'new' | 'rename' | 'delete' | 'reset'
  const active = sessions.find((s) => s.id === activeId)
  const menuRef = useRef(null)

  const setDialog = (value) => {
    if (menuRef.current) menuRef.current.open = false // close the menu once an action is chosen
    setDialogState(value)
    onDialog(value !== null)
  }

  return (
    <div className="session-selector">
      <label htmlFor="session-select" className="visually-hidden">Session</label>
      <select id="session-select" value={activeId ?? ''} onChange={(e) => onSwitch(Number(e.target.value))}>
        {sessions.map((s) => (
          <option key={s.id} value={s.id}>{s.name} ({s.solveCount})</option>
        ))}
      </select>
      <details className="menu" ref={menuRef}>
        <summary aria-label="Session actions">⋯</summary>
        <div className="menu-items" role="menu">
          <button type="button" role="menuitem" onClick={() => setDialog('new')}>New session</button>
          <button type="button" role="menuitem" onClick={() => setDialog('rename')} disabled={!active}>Rename</button>
          <button type="button" role="menuitem" onClick={() => setDialog('reset')} disabled={!active}>Reset (delete all solves)</button>
          <button type="button" role="menuitem" className="danger" onClick={() => setDialog('delete')} disabled={!active}>Delete session</button>
        </div>
      </details>
      {dialog === 'new' && (
        <NameDialog title="New session" initial="" submitLabel="Create" onSubmit={onCreate} onClose={() => setDialog(null)} />
      )}
      {dialog === 'rename' && active && (
        <NameDialog title="Rename session" initial={active.name} submitLabel="Rename"
          onSubmit={(name) => onRename(active.id, name)} onClose={() => setDialog(null)} />
      )}
      {dialog === 'delete' && active && (
        <ConfirmDialog title="Delete session"
          message={`Delete "${active.name}" and its ${active.solveCount} solves? This cannot be undone.`}
          confirmLabel="Delete session" onConfirm={() => onDelete(active.id)} onClose={() => setDialog(null)} />
      )}
      {dialog === 'reset' && active && (
        <ConfirmDialog title="Reset session"
          message={`Delete all ${active.solveCount} solves of "${active.name}"? The session itself is kept. This cannot be undone.`}
          confirmLabel="Delete all solves" onConfirm={() => onReset(active.id)} onClose={() => setDialog(null)} />
      )}
    </div>
  )
}

function NameDialog({ title, initial, submitLabel, onSubmit, onClose }) {
  const [name, setName] = useState(initial)
  const [error, setError] = useState(null)
  const [busy, setBusy] = useState(false)

  async function submit(event) {
    event.preventDefault()
    const trimmed = name.trim()
    if (!trimmed) return setError('Enter a name')
    if (trimmed.length > 50) return setError('At most 50 characters')
    setBusy(true)
    try {
      await onSubmit(trimmed)
      onClose()
    } catch (e) {
      setError(e.status === 409 ? 'You already have a session with this name' : e.fieldErrors?.name || e.message)
      setBusy(false)
    }
  }

  return (
    <Modal title={title} onClose={onClose}>
      <form onSubmit={submit} className="stack" noValidate>
        <label htmlFor="session-name">Name</label>
        <input id="session-name" value={name} maxLength={50} onChange={(e) => setName(e.target.value)}
          aria-invalid={error ? 'true' : 'false'} aria-describedby="session-name-error" />
        <p id="session-name-error" className="field-error" role={error ? 'alert' : undefined}>{error}</p>
        <div className="button-row end">
          <button type="button" className="secondary" onClick={onClose}>Cancel</button>
          <button type="submit" disabled={busy}>{submitLabel}</button>
        </div>
      </form>
    </Modal>
  )
}

export function ConfirmDialog({ title, message, confirmLabel, onConfirm, onClose }) {
  const [error, setError] = useState(null)
  const [busy, setBusy] = useState(false)

  async function confirm() {
    setBusy(true)
    try {
      await onConfirm()
      onClose()
    } catch (e) {
      setError(e.message)
      setBusy(false)
    }
  }

  return (
    <Modal title={title} onClose={onClose}>
      <p>{message}</p>
      {error && <p className="form-error" role="alert">{error}</p>}
      <div className="button-row end">
        <button type="button" className="secondary" onClick={onClose}>Cancel</button>
        <button type="button" className="danger" onClick={confirm} disabled={busy}>{confirmLabel}</button>
      </div>
    </Modal>
  )
}
