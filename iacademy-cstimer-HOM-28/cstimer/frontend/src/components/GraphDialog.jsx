import { useEffect, useMemo, useState } from 'react'
import Modal from './Modal.jsx'
import { fetchTrend } from '../api/timer.js'
import { buildChart } from '../utils/trendChart.js'
import { formatStat, formatTime } from '../utils/timeFormat.js'

const WIDTH = 760
const HEIGHT = 320

/**
 * csTimer's graph (HOM-36): every solve's time with the mo3 and ao100 trend lines, plain SVG. The rolling values
 * come from the backend (/stats/trend), which uses the same calculator as the stats panel, so the trimmed-average
 * rule exists only once. DNFs are red marks along the top and gaps in the lines.
 */
export default function GraphDialog({ sessionId, sessionName, revision, precision, onClose }) {
  const [trend, setTrend] = useState(null)
  const [error, setError] = useState(null)
  const [hover, setHover] = useState(-1)

  useEffect(() => {
    let active = true
    fetchTrend(sessionId).then((t) => active && setTrend(t)).catch((e) => active && setError(e.message))
    return () => { active = false }
  }, [sessionId, revision])

  const chart = useMemo(() => (trend ? buildChart(trend, WIDTH, HEIGHT) : null), [trend])

  function onMove(event) {
    const box = event.currentTarget.getBoundingClientRect()
    setHover(chart.indexAt(((event.clientX - box.left) / box.width) * WIDTH))
  }

  return (
    <Modal title={`Graph: ${sessionName}`} onClose={onClose} wide>
      {error && <p className="form-error" role="alert">{error}</p>}
      {!trend && !error && <p className="hint">Loading…</p>}
      {chart && chart.n === 0 && <p className="hint">No solves in this session yet. The graph appears after the first solve.</p>}
      {chart && chart.n > 0 && (
        <>
          <ul className="legend">
            <li><span className="swatch times" /> time</li>
            <li><span className="swatch mo3" /> mo3</li>
            <li><span className="swatch ao100" /> ao100</li>
            <li><span className="swatch dnf" /> DNF</li>
          </ul>
          <svg className="trend-chart" viewBox={`0 0 ${WIDTH} ${HEIGHT}`} role="img"
            aria-label={`Times of ${chart.n} solves with mo3 and ao100 trend lines`}
            onMouseMove={onMove} onMouseLeave={() => setHover(-1)}>
            {chart.ticks.map((t) => (
              <g key={t}>
                <line x1={chart.padding.left} x2={WIDTH - chart.padding.right} y1={chart.y(t)} y2={chart.y(t)} className="grid" />
                <text x={chart.padding.left - 6} y={chart.y(t) + 4} textAnchor="end" className="axis">{formatTime(t, 2)}</text>
              </g>
            ))}
            <text x={chart.padding.left} y={HEIGHT - 8} className="axis">1</text>
            <text x={WIDTH - chart.padding.right} y={HEIGHT - 8} textAnchor="end" className="axis">{chart.n}</text>
            <path d={chart.timesPath} className="line times" />
            <path d={chart.mo3Path} className="line mo3" />
            <path d={chart.ao100Path} className="line ao100" />
            {chart.dnfIndexes.map((i) => (
              <line key={i} x1={chart.x(i)} x2={chart.x(i)} y1={chart.padding.top} y2={chart.padding.top + 8} className="dnf-mark" />
            ))}
            {hover >= 0 && (
              <line x1={chart.x(hover)} x2={chart.x(hover)} y1={chart.padding.top} y2={HEIGHT - chart.padding.bottom} className="hover-line" />
            )}
          </svg>
          <p className="chart-tooltip" aria-live="polite">
            {hover >= 0
              ? `Solve ${hover + 1}: ${formatStat(trend.times[hover], precision)} · mo3 ${formatStat(trend.mo3[hover], precision)} · ao100 ${formatStat(trend.ao100[hover], precision)}`
              : 'Hover over the graph to see a solve.'}
          </p>
        </>
      )}
    </Modal>
  )
}
