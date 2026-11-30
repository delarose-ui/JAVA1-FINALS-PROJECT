import { useEffect, useId, useRef } from 'react'

/**
 * A simple accessible dialog: role="dialog", labelled by its title, Escape and the backdrop close it, focus moves
 * into it on open and back to the previous element on close. While any Modal is open the timer ignores keys.
 */
export default function Modal({ title, onClose, children, wide = false }) {
  const titleId = useId()
  const boxRef = useRef(null)

  useEffect(() => {
    const previous = document.activeElement
    const box = boxRef.current
    const first = box && box.querySelector('input, select, textarea, button:not(.modal-close)')
    ;(first || box)?.focus()
    return () => previous && previous.focus && previous.focus()
  }, [])

  useEffect(() => {
    function onKeyDown(event) {
      if (event.key === 'Escape') {
        event.stopPropagation()
        onClose()
      }
    }
    window.addEventListener('keydown', onKeyDown)
    return () => window.removeEventListener('keydown', onKeyDown)
  }, [onClose])

  return (
    <div className="modal-backdrop" onMouseDown={(e) => e.target === e.currentTarget && onClose()}>
      <div
        className={`modal${wide ? ' modal-wide' : ''}`}
        role="dialog"
        aria-modal="true"
        aria-labelledby={titleId}
        ref={boxRef}
        tabIndex={-1}
      >
        <div className="modal-header">
          <h2 id={titleId}>{title}</h2>
          <button type="button" className="modal-close" onClick={onClose} aria-label="Close">×</button>
        </div>
        {children}
      </div>
    </div>
  )
}
