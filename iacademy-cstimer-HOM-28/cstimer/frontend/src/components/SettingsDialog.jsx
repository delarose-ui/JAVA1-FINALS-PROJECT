import { useState } from 'react'
import Modal from './Modal.jsx'

/**
 * Settings (HOM-33). Decision: every option saves as soon as it changes (no Save button). If the server refuses,
 * the control goes back to the saved value and an error is shown. There is deliberately no puzzle selector and no
 * ao5/ao12 option: this replica is 3x3 only.
 */
export default function SettingsDialog({ settings, email, onChange, onLogout, onClose }) {
  const [error, setError] = useState(null)
  const [saving, setSaving] = useState(false)

  async function change(changes) {
    setSaving(true)
    setError(null)
    try {
      await onChange(changes)
    } catch (e) {
      setError(`Could not save: ${e.message}`)
    } finally {
      setSaving(false)
    }
  }

  return (
    <Modal title="Settings" onClose={onClose}>
      <div className="settings-list">
        <label className="setting">
          <input type="checkbox" checked={settings.inspectionEnabled} disabled={saving}
            onChange={(e) => change({ inspectionEnabled: e.target.checked })} />
          <span>
            Inspection time
            <small>15 s WCA inspection before each solve; over 15 s is +2, over 17 s is DNF</small>
          </span>
        </label>
        <label className="setting">
          <input type="checkbox" checked={settings.hideTimeWhileRunning} disabled={saving}
            onChange={(e) => change({ hideTimeWhileRunning: e.target.checked })} />
          <span>
            Hide time while solving
            <small>Shows "Solving..." instead of the running time</small>
          </span>
        </label>
        <fieldset className="setting" disabled={saving}>
          <legend>Time precision</legend>
          {[2, 3].map((digits) => (
            <label key={digits} className="radio">
              <input type="radio" name="precision" value={digits} checked={settings.timePrecision === digits}
                onChange={() => change({ timePrecision: digits })} />
              {digits === 2 ? '0.01 s (12.34)' : '0.001 s (12.345)'}
            </label>
          ))}
        </fieldset>
      </div>
      {error && <p className="form-error" role="alert">{error}</p>}
      <p className="hint" aria-live="polite">{saving ? 'Saving…' : 'Changes are saved automatically.'}</p>
      <div className="button-row end">
        <span className="hint">Signed in as {email}</span>
        <button type="button" className="secondary" onClick={onLogout}>Log out</button>
      </div>
    </Modal>
  )
}
