import { fuseFraction } from '../timer/timeAttack.js'

// The fuse is one cubic Bezier curve from the watermelon's stem to the tip.
const FUSE = { p0: [100, 104], p1: [100, 70], p2: [150, 76], p3: [152, 22] }

function bezierPoint(t) {
  const u = 1 - t
  const [a, b, c, d] = [FUSE.p0, FUSE.p1, FUSE.p2, FUSE.p3]
  const at = (i) => u ** 3 * a[i] + 3 * u ** 2 * t * b[i] + 3 * u * t ** 2 * c[i] + t ** 3 * d[i]
  return [at(0), at(1)]
}

// Flying pieces for the burst: [dx, dy] in px, spin in degrees.
const SEEDS = [[-70, -60, 200], [-40, -90, -150], [10, -100, 120], [60, -80, -220], [85, -30, 90],
  [-90, -10, -90], [-65, 30, 160], [70, 25, -120], [-20, 60, 240], [30, 70, -200]]
const DROPS = [[-100, -40], [-80, -85], [-30, -110], [30, -115], [80, -90], [105, -45], [95, 20], [-95, 15]]

/**
 * The Time Attack side visual: a watermelon with a lit fuse. The fuse burns down as the countdown runs out.
 * state: 'idle' (fuse unlit), 'burning' (fuse lit and shrinking), 'burst' (the countdown reached zero).
 */
export default function WatermelonFuse({ tier, elapsed, state }) {
  const burned = state === 'burning' ? fuseFraction(tier, elapsed) : state === 'burst' ? 1 : 0
  const [sparkX, sparkY] = bezierPoint(1 - burned)
  const urgent = state === 'burning' && burned > 0.8
  return (
    <div className={`watermelon watermelon-${state}${urgent ? ' urgent' : ''}`} role="img"
      aria-label={state === 'burst' ? 'The watermelon burst' : `Watermelon with a fuse, ${Math.round((1 - burned) * 100)} percent left`}>
      <svg viewBox="0 0 200 220" aria-hidden="true">
        {state !== 'burst' && (
          <g className="melon-body">
            <ellipse cx="100" cy="150" rx="74" ry="64" fill="#2f9e44" />
            <path d="M100 86 C 82 120, 82 180, 100 214" stroke="#1b6b2c" strokeWidth="9" fill="none" strokeLinecap="round" />
            <path d="M100 86 C 62 110, 50 170, 72 205" stroke="#1b6b2c" strokeWidth="7" fill="none" strokeLinecap="round" />
            <path d="M100 86 C 138 110, 150 170, 128 205" stroke="#1b6b2c" strokeWidth="7" fill="none" strokeLinecap="round" />
            <ellipse cx="78" cy="125" rx="16" ry="9" fill="#fff" opacity="0.18" transform="rotate(-30 78 125)" />
            <rect x="94" y="98" width="12" height="12" rx="3" fill="#6b4a1f" />
          </g>
        )}

        {state === 'burst' && (
          <g>
            <g className="half half-left">
              <path d="M100 86 C 40 90, 28 190, 100 214 Z" fill="#ff4d6d" />
              <path d="M100 86 C 40 90, 28 190, 100 214" stroke="#2f9e44" strokeWidth="9" fill="none" />
            </g>
            <g className="half half-right">
              <path d="M100 86 C 160 90, 172 190, 100 214 Z" fill="#ff4d6d" />
              <path d="M100 86 C 160 90, 172 190, 100 214" stroke="#2f9e44" strokeWidth="9" fill="none" />
            </g>
            {SEEDS.map(([dx, dy, spin], i) => (
              <ellipse key={i} className="seed" cx="100" cy="150" rx="3" ry="5" fill="#222"
                style={{ '--dx': `${dx}px`, '--dy': `${dy}px`, '--spin': `${spin}deg` }} />
            ))}
            {DROPS.map(([dx, dy], i) => (
              <circle key={i} className="drop" cx="100" cy="150" r="7" fill="#ff4d6d"
                style={{ '--dx': `${dx}px`, '--dy': `${dy}px` }} />
            ))}
          </g>
        )}

        {state !== 'burst' && burned < 1 && (
          <>
            <path d={`M${FUSE.p0} C ${FUSE.p1} ${FUSE.p2} ${FUSE.p3}`} pathLength="1" fill="none" stroke="#d9c7a1"
              strokeWidth="4" strokeLinecap="round" strokeDasharray={`${1 - burned} 1`} />
            {state === 'burning' && (
              <g className="spark" transform={`translate(${sparkX} ${sparkY})`}>
                <circle r="9" fill="#ffb703" opacity="0.35" />
                <circle r="5" fill="#ff7b00" />
                <circle r="2.5" fill="#fff3b0" />
              </g>
            )}
          </>
        )}
      </svg>
    </div>
  )
}
