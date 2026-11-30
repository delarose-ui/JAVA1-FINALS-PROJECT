import { formatStat } from '../utils/timeFormat.js'

/**
 * The statistics table beside the timer (HOM-30): single, mo3 and ao100 (current and best), then the session
 * average and mean and the solve count. This project has no ao5 and no ao12.
 */
export default function StatsPanel({ stats, precision }) {
  const s = stats
  const cell = (stat) => formatStat(stat, precision)
  const rows = [
    ['single', s?.single?.current, s?.single?.best],
    ['mo3', s?.mo3?.current, s?.mo3?.best],
    ['ao100', s?.ao100?.current, s?.ao100?.best],
  ]
  const valid = s ? s.count - s.dnfCount : 0
  return (
    <section className="stats-panel" aria-label="Statistics">
      <table>
        <thead>
          <tr>
            <th scope="col"><span className="visually-hidden">Statistic</span></th>
            <th scope="col">current</th>
            <th scope="col">best</th>
          </tr>
        </thead>
        <tbody>
          {rows.map(([name, current, best]) => (
            <tr key={name}>
              <th scope="row">{name}</th>
              <td>{cell(current)}</td>
              <td className={best && !best.dnf ? 'best' : undefined}>{cell(best)}</td>
            </tr>
          ))}
        </tbody>
      </table>
      <dl className="session-summary">
        <div><dt>session avg:</dt><dd>{cell(s?.sessionAverage)}</dd></div>
        <div><dt>session mean:</dt><dd>{cell(s?.sessionMean)}</dd></div>
        <div><dt>solves:</dt><dd>{s ? `${valid}/${s.count}` : '-'}</dd></div>
      </dl>
    </section>
  )
}
