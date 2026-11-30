import { useState } from 'react'
import Modal from './Modal.jsx'
import { downloadExport, importFile } from '../api/timer.js'
import { previewImport } from '../utils/importPreview.js'

/** Export the active session as CSV or JSON, or import a file into it (HOM-38). */
export default function TransferDialog({ session, onImported, onClose }) {
  const [message, setMessage] = useState(null)
  const [error, setError] = useState(null)
  const [file, setFile] = useState(null)
  const [preview, setPreview] = useState(null)
  const [result, setResult] = useState(null)
  const [busy, setBusy] = useState(false)

  async function exportAs(format) {
    setError(null)
    setMessage(null)
    try {
      const name = await downloadExport(session.id, format)
      setMessage(`Downloaded ${name}`)
    } catch (e) {
      setError(`Export failed: ${e.message}`)
    }
  }

  async function choose(event) {
    const chosen = event.target.files && event.target.files[0]
    setResult(null)
    setError(null)
    setPreview(null)
    setFile(null)
    if (!chosen) return
    try {
      setPreview(previewImport(chosen.name, await chosen.text()))
      setFile(chosen)
    } catch (e) {
      setError(e.message)
    }
  }

  async function confirmImport() {
    setBusy(true)
    setError(null)
    try {
      const outcome = await importFile(session.id, file)
      setResult(outcome)
      setFile(null)
      setPreview(null)
      await onImported()
    } catch (e) {
      setError(`Import failed, nothing was saved: ${e.message}`)
    } finally {
      setBusy(false)
    }
  }

  return (
    <Modal title={`Export / import: ${session.name}`} onClose={onClose}>
      <h3>Export</h3>
      <div className="button-row">
        <button type="button" onClick={() => exportAs('csv')}>Download CSV</button>
        <button type="button" onClick={() => exportAs('json')}>Download JSON</button>
      </div>
      {message && <p className="ok" role="status">{message}</p>}

      <h3>Import into this session</h3>
      <label htmlFor="import-file">CSV or JSON file (at most 10,000 solves)</label>
      <input id="import-file" type="file" accept=".csv,.json,text/csv,application/json" onChange={choose} />
      {preview && (
        <div className="button-row">
          <span>{preview.count} solve{preview.count === 1 ? '' : 's'} found ({preview.format.toUpperCase()}).</span>
          <button type="button" onClick={confirmImport} disabled={busy || preview.count === 0}>
            {busy ? 'Importing…' : `Import ${preview.count}`}
          </button>
        </div>
      )}
      {error && <p className="form-error" role="alert">{error}</p>}
      {result && (
        <div className="form-success" role="status">
          Imported {result.imported}, skipped {result.skipped}.
          {result.errors.length > 0 && (
            <ul>{result.errors.map((line) => <li key={line}>{line}</li>)}</ul>
          )}
        </div>
      )}
    </Modal>
  )
}
