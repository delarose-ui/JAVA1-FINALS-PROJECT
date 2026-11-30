import { faceletsToCells } from '../utils/cubeNet.js'

/** 2D net of the scrambled cube (HOM-21), drawn as SVG so it scales with its container. */
export default function CubeNet({ facelets }) {
  let cells
  try {
    cells = faceletsToCells(facelets)
  } catch {
    return null
  }
  return (
    <svg className="cube-net" viewBox="-0.1 -0.1 12.2 9.2" role="img" aria-label="Scramble preview: cube net">
      {cells.map((cell) => (
        <rect
          key={`${cell.face}-${cell.x}-${cell.y}`}
          x={cell.x + 0.04}
          y={cell.y + 0.04}
          width={0.92}
          height={0.92}
          rx={0.1}
          fill={cell.color}
          stroke="#111"
          strokeWidth={0.04}
        />
      ))}
    </svg>
  )
}
