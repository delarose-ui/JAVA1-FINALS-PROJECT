import { formatSolve } from '../utils/timeFormat.js'

/** Shown while solves wait in the retry queue (HOM-46). Fixed at the bottom of the screen, so it never moves the timer. */
export default function RetryBanner({ items, precision, onRetry, onDiscard }) {
  // A solve whose first attempt is still on its way is normal: only failed attempts are worth a banner.
  const pending = items.filter((i) => i.status === 'pending' && i.attempts > 0)
  const rejected = items.filter((i) => i.status === 'rejected')
  if (pending.length === 0 && rejected.length === 0) return null
  return (
    <div className="retry-banner" role="status">
      {pending.length > 0 && (
        <p>
          {pending.length} solve{pending.length === 1 ? ' is' : 's are'} not saved yet
          {pending[0].error ? ` (${pending[0].error})` : ''}. They are kept on this device and retried automatically.{' '}
          <button type="button" className="link-button" onClick={onRetry}>Retry now</button>
        </p>
      )}
      {rejected.map((item) => (
        <p key={item.clientId} className="error">
          The server refused {formatSolve(item.body, precision)}: {item.error}{' '}
          <button type="button" className="link-button" onClick={() => onDiscard(item.clientId)}>Discard</button>
        </p>
      ))}
    </div>
  )
}
