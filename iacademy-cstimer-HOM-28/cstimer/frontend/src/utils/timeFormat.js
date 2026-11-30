// Time display for the timer, the times list and the stats panel. All times are whole milliseconds.
// Digits are truncated, not rounded, like csTimer and the WCA: 12.349 s shows as 12.34 with 2 decimals.

/** 12340 -> "12.34", 62450 -> "1:02.45", 754560 -> "12:34.56". precision is 2 or 3 decimals. */
export function formatTime(ms, precision = 2) {
  if (ms === null || ms === undefined || Number.isNaN(ms)) return '-'
  const digits = precision === 3 ? 3 : 2
  const total = Math.max(0, Math.floor(ms))
  const minutes = Math.floor(total / 60000)
  const seconds = Math.floor((total % 60000) / 1000)
  const fraction = Math.floor((total % 1000) / (digits === 3 ? 1 : 10))
  const fractionText = String(fraction).padStart(digits, '0')
  if (minutes > 0) return `${minutes}:${String(seconds).padStart(2, '0')}.${fractionText}`
  return `${seconds}.${fractionText}`
}

/**
 * One solve as csTimer shows it: "12.34", "+2" as "14.34+" (the time with the penalty added) and DNF as
 * "DNF(12.34)" (the raw time). A DNF typed by hand without a time (timeMs of 1 ms or less) shows as just "DNF".
 */
export function formatSolve(solve, precision = 2) {
  if (!solve) return '-'
  if (solve.penalty === 'DNF') return solve.timeMs <= 1 ? 'DNF' : `DNF(${formatTime(solve.timeMs, precision)})`
  if (solve.penalty === 'PLUS_TWO') return `${formatTime(solve.timeMs + 2000, precision)}+`
  return formatTime(solve.timeMs, precision)
}

/** A statistic from the API: null -> "-", { dnf: true } -> "DNF", { timeMs } -> the formatted time. */
export function formatStat(stat, precision = 2) {
  if (!stat) return '-'
  if (stat.dnf) return 'DNF'
  return formatTime(stat.timeMs, precision)
}

/** Effective time used for sorting and graphs: +2 adds 2000 ms, DNF is null. */
export function effectiveTime(solve) {
  if (solve.penalty === 'DNF') return null
  return solve.penalty === 'PLUS_TWO' ? solve.timeMs + 2000 : solve.timeMs
}
