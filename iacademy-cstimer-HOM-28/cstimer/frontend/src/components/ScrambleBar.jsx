import { useState } from 'react'
import CubeNet from './CubeNet.jsx'

/** Scramble text with previous / next / copy, and the cube net preview (HOM-21). */
export default function ScrambleBar({ scrambles }) {
  const { current, loading, error, canPrev, prev, next, retry } = scrambles
  const [copied, setCopied] = useState(false)

  async function copy() {
    if (!current) return
    try {
      await navigator.clipboard.writeText(current.scramble)
      setCopied(true)
      setTimeout(() => setCopied(false), 1500)
    } catch {
      setCopied(false)
    }
  }

  return (
    <section className="scramble-bar" aria-label="Scramble">
      <div className="scramble-row">
        <button type="button" className="icon-button" onClick={prev} disabled={!canPrev} aria-label="Previous scramble">‹</button>
        <p className="scramble-text" aria-live="polite">
          {current ? current.scramble : error ? '' : <span className="skeleton">Loading scramble…</span>}
        </p>
        <button type="button" className="icon-button" onClick={next} disabled={loading} aria-label="Next scramble">›</button>
        <button type="button" className="icon-button" onClick={copy} disabled={!current} aria-label="Copy scramble">
          {copied ? '✓' : '⧉'}
        </button>
      </div>
      {error && (
        <p className="inline-error" role="alert">
          Could not load a scramble: {error}{' '}
          <button type="button" className="link-button" onClick={retry}>Retry</button>
        </p>
      )}
      {current && <CubeNet facelets={current.facelets} />}
    </section>
  )
}
