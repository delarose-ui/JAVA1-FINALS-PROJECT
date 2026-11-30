import { TIERS, isUnlocked, tierLabel } from '../timer/timeAttack.js'

/** Tier picker above the timer: Sub-60 ... Sub-10. Locked tiers open when the one before is cleared. */
export default function TimeAttackPanel({ tier, cleared, onSelect, note }) {
  return (
    <section className="attack-panel" aria-label="Time Attack">
      <div className="tier-row" role="group" aria-label="Target time">
        {TIERS.map((t) => {
          const open = isUnlocked(t, cleared)
          return (
            <button key={t} type="button" className={`tier${cleared.includes(t) ? ' cleared' : ''}`}
              aria-pressed={tier === t} disabled={!open} title={open ? undefined : `Clear ${tierLabel(t + 10)} first`}
              onClick={() => onSelect(t)}>
              {tierLabel(t)}{cleared.includes(t) ? ' ✓' : ''}{!open ? ' 🔒' : ''}
            </button>
          )
        })}
      </div>
      <p className={`attack-note${note ? ` ${note.kind}` : ''}`} role="status" aria-live="polite">
        {note ? note.text : `Finish under ${tier} seconds before the fuse burns out.`}
      </p>
    </section>
  )
}
