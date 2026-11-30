// Counts the solves in an import file before it is sent (HOM-38), so the user can confirm "Import 120 solves?".
// The server does the real validation; this only has to count rows and recognise files that cannot be read.

/** @returns { count, format } or throws an Error with a readable message. */
export function previewImport(fileName, text) {
  const body = String(text ?? '').replace(/^﻿/, '')
  if (!body.trim()) throw new Error('The file is empty')
  const lower = String(fileName ?? '').toLowerCase()
  const looksJson = lower.endsWith('.json') || (!lower.endsWith('.csv') && /^\s*[[{]/.test(body))
  if (looksJson) {
    let data
    try {
      data = JSON.parse(body)
    } catch {
      throw new Error('This is not a valid JSON file')
    }
    const solves = Array.isArray(data) ? data : data && data.solves
    if (!Array.isArray(solves)) throw new Error('The JSON file has no "solves" list')
    return { count: solves.length, format: 'json' }
  }
  const rows = countCsvRows(body)
  if (rows === 0) throw new Error('The CSV file has no header line')
  const header = body.split(/\r?\n/, 1)[0].toLowerCase().split(',').map((h) => h.trim())
  if (!header.includes('time_ms') || !header.includes('scramble')) {
    throw new Error('The CSV file needs a header line with time_ms and scramble columns')
  }
  return { count: rows - 1, format: 'csv' }
}

/** Number of non-blank CSV records; line breaks inside quoted cells do not start a new record. */
export function countCsvRows(text) {
  let rows = 0
  let quoted = false
  let content = false
  for (let i = 0; i < text.length; i++) {
    const c = text[i]
    if (c === '"') quoted = !quoted
    if (!quoted && (c === '\n' || c === '\r')) {
      if (content) rows++
      content = false
      if (c === '\r' && text[i + 1] === '\n') i++
    } else if (!/\s/.test(c)) {
      content = true
    }
  }
  if (content) rows++
  return rows
}
