// Geometry for the time trend graph (HOM-36), kept out of the component so it can be tested.
// Input is the API's trend: { solveIds, times, mo3, ao100 }, each list one entry per solve, oldest first, every
// entry null or { timeMs, dnf }.

const valueOf = (stat) => (stat && !stat.dnf ? stat.timeMs : null)

/** SVG path through the points; a null value (DNF or not enough solves) leaves a gap. */
export function linePath(values, x, y) {
  let path = ''
  let drawing = false
  values.forEach((value, i) => {
    if (value === null) {
      drawing = false
      return
    }
    path += `${drawing ? 'L' : 'M'}${x(i).toFixed(1)},${y(value).toFixed(1)}`
    drawing = true
  })
  return path
}

/** Everything the chart draws, for a plot of the given pixel size. */
export function buildChart(trend, width, height, padding = { left: 48, right: 12, top: 12, bottom: 28 }) {
  const n = trend.times.length
  const times = trend.times.map(valueOf)
  const mo3 = trend.mo3.map(valueOf)
  const ao100 = trend.ao100.map(valueOf)
  const all = [...times, ...mo3, ...ao100].filter((v) => v !== null)
  let min = all.length ? Math.min(...all) : 0
  let max = all.length ? Math.max(...all) : 1000
  if (max - min < 1000) {
    min -= 500
    max += 500
  }
  min = Math.max(0, min)
  const plotW = width - padding.left - padding.right
  const plotH = height - padding.top - padding.bottom
  const x = (i) => padding.left + (n <= 1 ? plotW / 2 : (i / (n - 1)) * plotW)
  const y = (v) => padding.top + plotH - ((v - min) / (max - min)) * plotH
  const ticks = [0, 0.25, 0.5, 0.75, 1].map((f) => min + f * (max - min))
  return {
    n,
    x,
    y,
    ticks,
    timesPath: linePath(times, x, y),
    mo3Path: linePath(mo3, x, y),
    ao100Path: linePath(ao100, x, y),
    dnfIndexes: trend.times.map((t, i) => (t && t.dnf ? i : -1)).filter((i) => i >= 0),
    /** Index of the solve closest to a pixel x position. */
    indexAt(px) {
      if (n === 0) return -1
      if (n === 1) return 0
      const i = Math.round(((px - padding.left) / plotW) * (n - 1))
      return Math.min(n - 1, Math.max(0, i))
    },
    padding,
  }
}
