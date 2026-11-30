/** True when a key event comes from a text field, so timer shortcuts must ignore it. */
export function isTypingTarget(target) {
  if (!target || typeof target !== 'object') return false
  const tag = (target.tagName || '').toUpperCase()
  if (tag === 'TEXTAREA' || tag === 'SELECT') return true
  if (tag === 'INPUT') {
    const type = (target.type || 'text').toLowerCase()
    return !['button', 'checkbox', 'radio', 'submit', 'reset', 'range', 'color', 'file'].includes(type)
  }
  return Boolean(target.isContentEditable)
}
