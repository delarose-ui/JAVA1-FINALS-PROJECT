import { useEffect, useRef } from 'react'

// Juice blobs splashed across the screen: [left %, top %, size vw].
const SPLASHES = [[8, 12, 22], [30, 6, 16], [55, 10, 26], [80, 8, 20], [92, 30, 18], [12, 45, 24], [45, 40, 30],
  [75, 50, 22], [6, 78, 20], [28, 82, 26], [58, 80, 18], [86, 76, 24]]

/** "You lost" screen: juice splashes over the whole screen when the watermelon bursts. */
export default function LostOverlay({ tierLabel, onRetry, onClose }) {
  const retryRef = useRef(null)
  useEffect(() => {
    retryRef.current?.focus()
    const onKey = (event) => { if (event.key === 'Escape') onClose() }
    window.addEventListener('keydown', onKey)
    return () => window.removeEventListener('keydown', onKey)
  }, [onClose])

  return (
    <div className="lost-overlay" role="alertdialog" aria-modal="true" aria-labelledby="lost-title">
      <div className="lost-juice" aria-hidden="true">
        {SPLASHES.map(([left, top, size], i) => (
          <span key={i} style={{ left: `${left}%`, top: `${top}%`, width: `${size}vw`, height: `${size}vw`, animationDelay: `${i * 35}ms` }} />
        ))}
      </div>
      <div className="lost-card">
        <h2 id="lost-title">You lost!</h2>
        <p>The fuse burned out before you finished {tierLabel}.</p>
        <div className="lost-actions">
          <button ref={retryRef} type="button" onClick={onRetry}>Try again</button>
          <button type="button" className="secondary" onClick={onClose}>Close</button>
        </div>
      </div>
    </div>
  )
}
