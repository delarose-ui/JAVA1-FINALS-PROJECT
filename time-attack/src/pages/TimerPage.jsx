import { useCallback, useEffect, useMemo, useRef, useState } from 'react'
import { useAuth } from '../hooks/useAuth.js'
import { tokenUserId } from '../utils/tokenStorage.js'
import { useScrambles } from '../hooks/useScrambles.js'
import { useSolveQueue } from '../hooks/useSolveQueue.js'
import { useTimer } from '../hooks/useTimer.js'
import { useTimerData } from '../hooks/useTimerData.js'
import { PHASE } from '../timer/timerMachine.js'
import { clearsTier, isExpired, loadProgress, nextTier, saveProgress, tierLabel, tierMs, withClear } from '../timer/timeAttack.js'
import GraphDialog from '../components/GraphDialog.jsx'
import PenaltyBar from '../components/PenaltyBar.jsx'
import RetryBanner from '../components/RetryBanner.jsx'
import ScrambleBar from '../components/ScrambleBar.jsx'
import { ConfirmDialog } from '../components/SessionSelector.jsx'
import SettingsDialog from '../components/SettingsDialog.jsx'
import SolveDetailDialog from '../components/SolveDetailDialog.jsx'
import StatsPanel from '../components/StatsPanel.jsx'
import LostOverlay from '../components/LostOverlay.jsx'
import TimeAttackPanel from '../components/TimeAttackPanel.jsx'
import TimerDisplay from '../components/TimerDisplay.jsx'
import TimesList from '../components/TimesList.jsx'
import TopBar from '../components/TopBar.jsx'
import TransferDialog from '../components/TransferDialog.jsx'
import TypingEntry from '../components/TypingEntry.jsx'
import WatermelonFuse from '../components/WatermelonFuse.jsx'

const MODE_KEY = 'cstimer.inputMode'
const readMode = () => {
  try {
    const saved = localStorage.getItem(MODE_KEY)
    return saved === 'typing' || saved === 'attack' ? saved : 'timer'
  } catch {
    return 'timer'
  }
}

/** The timer page: scramble, timer, last-solve actions, stats and times list (HOM-21 to HOM-46). */
export default function TimerPage() {
  const { user, token, signOut } = useAuth()
  const data = useTimerData()
  const scrambles = useScrambles()
  const [dialog, setDialog] = useState(null) // 'settings' | 'graph' | 'transfer' | 'deleteLast' | { solve }
  const [sessionDialogOpen, setSessionDialogOpen] = useState(false)
  const [mode, setModeState] = useState(readMode)
  const [tab, setTab] = useState('timer') // small screens only: 'timer' | 'stats' | 'times'
  const [actionError, setActionError] = useState(null)
  const [attack, setAttack] = useState(loadProgress) // Time Attack: { tier, cleared }
  const [attackNote, setAttackNote] = useState(null) // { kind: 'won' | 'missed', text }
  const [lost, setLost] = useState(false) // the countdown ran out: show the burst and the "You lost" screen
  const areaRef = useRef(null)

  const queue = useSolveQueue({
    // From the token, not the profile: the profile cannot be loaded while the server is down, the token can.
    userId: tokenUserId(token) ?? user?.id,
    onSaved: (item, saved) => data.solveSaved(item.sessionId, saved),
  })

  const settings = data.settings
  const precision = settings?.timePrecision ?? 2
  const activeSession = data.sessions.find((s) => s.id === data.activeId)
  const pending = queue.items.filter((i) => i.sessionId === data.activeId)

  const saveSolve = useCallback((timeMs, penalty) => {
    if (data.activeId === null) return
    const scramble = scrambles.current?.scramble || '(no scramble)'
    queue.enqueue(data.activeId, { timeMs, penalty, scramble, solvedAt: new Date().toISOString() })
    scrambles.consume()
  }, [data.activeId, queue, scrambles])

  const onSolveFinished = useCallback((result) => {
    // solvedAt is when the solve ended: start + duration.
    if (data.activeId === null) return
    const scramble = scrambles.current?.scramble || '(no scramble)'
    const solvedAt = new Date(result.startedAt + result.timeMs).toISOString()
    queue.enqueue(data.activeId, { timeMs: result.timeMs, penalty: result.penalty, scramble, solvedAt })
    scrambles.consume()
    setActionError(null)
    if (mode === 'attack') judgeAttack(result)
  }, [data.activeId, queue, scrambles, mode, attack]) // eslint-disable-line react-hooks/exhaustive-deps

  /** A solve finished in time (the countdown never hit zero): did it clear the tier, penalty included? */
  function judgeAttack(result) {
    const label = tierLabel(attack.tier)
    if (clearsTier(attack.tier, result)) {
      const progress = withClear(attack, attack.tier)
      setAttack(progress)
      saveProgress(progress)
      const next = nextTier(attack.tier)
      setAttackNote({ kind: 'won', text: next ? `${label} cleared! Next up: ${tierLabel(next)}.` : `${label} cleared! You beat every tier.` })
    } else {
      setAttackNote({ kind: 'missed', text: `Stopped in time, but the penalty put you over ${label}. Try again.` })
    }
  }

  const anyDialog = dialog !== null || sessionDialogOpen
  const timer = useTimer({
    enabled: !anyDialog && !lost && mode !== 'typing' && data.activeId !== null,
    inspectionEnabled: Boolean(settings?.inspectionEnabled),
    onSolveFinished,
    areaRef,
  })
  const inspecting = timer.state.inspectionStart !== null
  const attackOn = mode === 'attack'

  // Time Attack: when the countdown reaches zero the solve is thrown away and the watermelon bursts.
  useEffect(() => {
    if (attackOn && timer.phase === PHASE.RUNNING && isExpired(attack.tier, timer.elapsed)) {
      timer.abort()
      setLost(true)
      setAttackNote(null)
    }
  }, [attackOn, attack.tier, timer.phase, timer.elapsed, timer.abort]) // eslint-disable-line react-hooks/exhaustive-deps
  useEffect(() => {
    if (timer.phase === PHASE.RUNNING) setAttackNote(null)
  }, [timer.phase])
  const selectTier = (tier) => {
    const progress = { ...attack, tier }
    setAttack(progress)
    saveProgress(progress)
    setAttackNote(null)
  }
  const fuseState = lost ? 'burst' : attackOn && timer.phase === PHASE.RUNNING ? 'burning' : 'idle'
  const focus = inspecting || [PHASE.HOLDING, PHASE.READY, PHASE.RUNNING].includes(timer.phase)

  // The last solve: a queued one first (it is newer), else the newest saved one.
  const lastPending = pending[pending.length - 1]
  const lastSaved = data.solves[0]
  const lastShown = lastPending ? lastPending.body : lastSaved
  const lastActionable = lastPending ? null : lastSaved

  const runAction = useCallback(async (action) => {
    setActionError(null)
    try {
      await action()
    } catch (e) {
      setActionError(e.message)
    }
  }, [])

  const setMode = (next) => {
    setModeState(next)
    try { localStorage.setItem(MODE_KEY, next) } catch { /* not remembered */ }
  }

  const totalSolves = useMemo(() => activeSession?.solveCount ?? data.solves.length, [activeSession, data.solves.length])
  const total = Math.max(totalSolves, data.solves.length)

  if (data.loadError && !settings) {
    return (
      <main className="page">
        <p className="form-error" role="alert">Could not load your sessions: {data.loadError} Retrying automatically…</p>
        {queue.items.length > 0 && (
          <p className="hint">{queue.items.length} solve(s) are kept on this device and will be saved when the server is back.</p>
        )}
        <button type="button" onClick={data.reload}>Try again now</button>
      </main>
    )
  }

  return (
    <div className={`timer-page${focus ? ' focus' : ''}`} data-tab={tab}>
      <TopBar user={user} data={data} hidden={focus} onOpen={setDialog} onDialog={setSessionDialogOpen} onLogout={signOut} />

      <nav className={`mobile-tabs${focus ? ' focus-hidden' : ''}`} aria-label="Panels">
        {['timer', 'stats', 'times'].map((name) => (
          <button key={name} type="button" aria-pressed={tab === name} onClick={() => setTab(name)}>
            {name[0].toUpperCase() + name.slice(1)}
          </button>
        ))}
      </nav>

      <div className="timer-layout">
        <aside className={`panel panel-stats${focus ? ' focus-hidden' : ''}`}>
          <StatsPanel stats={data.stats} precision={precision} />
        </aside>

        <main className="panel-center">
          <div className={focus ? 'focus-hidden' : undefined}>
            <ScrambleBar scrambles={scrambles} />
            <RetryBanner items={queue.items} precision={precision} onRetry={queue.retryNow} onDiscard={queue.discard} />
            {attackOn && <TimeAttackPanel tier={attack.tier} cleared={attack.cleared} onSelect={selectTier} note={attackNote} />}
          </div>

          <div className={`attack-stage${attackOn ? ' on' : ''}`}>
          <div className="timer-area" ref={areaRef}>
            {mode !== 'typing' ? (
              <TimerDisplay
                phase={timer.phase}
                elapsed={timer.elapsed}
                inspecting={inspecting}
                precision={precision}
                hideWhileRunning={Boolean(settings?.hideTimeWhileRunning)}
                lastSolve={lastShown}
                limitMs={attackOn ? tierMs(attack.tier) : null}
              />
            ) : (
              <TypingEntry disabled={data.activeId === null} onSubmit={({ timeMs, penalty }) => saveSolve(timeMs, penalty)} />
            )}
          </div>
          {attackOn && <WatermelonFuse tier={attack.tier} elapsed={timer.elapsed} state={fuseState} />}
          </div>

          <div className={focus ? 'focus-hidden' : undefined}>
            <PenaltyBar
              lastSolve={lastActionable}
              enabled={!anyDialog && !focus}
              onPenalty={(penalty) => lastActionable && runAction(() => data.updateSolve(lastActionable.id, { penalty }))}
              onDelete={() => lastActionable && setDialog('deleteLast')}
            />
            {actionError && <p className="inline-error" role="alert">{actionError}</p>}
            <div className="mode-toggle" role="group" aria-label="Input mode">
              <button type="button" aria-pressed={mode === 'timer'} onClick={() => setMode('timer')}>Timer</button>
              <button type="button" aria-pressed={mode === 'typing'} onClick={() => setMode('typing')}>Typing</button>
              <button type="button" aria-pressed={mode === 'attack'} onClick={() => setMode('attack')}>Time Attack</button>
            </div>
            <p className="keyboard-hint">
              {mode !== 'typing'
                ? settings?.inspectionEnabled
                  ? 'Press Space to inspect, then hold Space to arm and release to start. Any key stops.'
                  : 'Hold Space to arm, release to start, any key to stop. Esc cancels.'
                : 'Type a time and press Enter.'}
              {' '}Ctrl+1 OK · Ctrl+2 +2 · Ctrl+3 DNF · Ctrl+Z delete last
            </p>
          </div>
        </main>

        <aside className={`panel panel-times${focus ? ' focus-hidden' : ''}`}>
          <TimesList
            solves={data.solves}
            total={total}
            pending={pending}
            precision={precision}
            hasMore={data.hasMore}
            onLoadMore={() => runAction(data.loadMore)}
            onOpen={(solve) => setDialog({ solve })}
          />
        </aside>
      </div>

      {lost && (
        <LostOverlay tierLabel={tierLabel(attack.tier)} onClose={() => setLost(false)} onRetry={() => setLost(false)} />
      )}

      {dialog === 'settings' && settings && (
        <SettingsDialog settings={settings} email={user?.email} onChange={data.updateSettings}
          onLogout={signOut} onClose={() => setDialog(null)} />
      )}
      {dialog === 'graph' && activeSession && (
        <GraphDialog sessionId={activeSession.id} sessionName={activeSession.name} revision={data.revision}
          precision={precision} onClose={() => setDialog(null)} />
      )}
      {dialog === 'transfer' && activeSession && (
        <TransferDialog session={activeSession} onImported={data.afterImport} onClose={() => setDialog(null)} />
      )}
      {dialog === 'deleteLast' && lastActionable && (
        <ConfirmDialog title="Delete last solve" message="Delete the last solve? This cannot be undone."
          confirmLabel="Delete" onConfirm={() => data.deleteSolve(lastActionable.id)} onClose={() => setDialog(null)} />
      )}
      {dialog && dialog.solve && (
        <SolveDetailDialog
          solve={data.solves.find((s) => s.id === dialog.solve.id) || dialog.solve}
          number={total - data.solves.findIndex((s) => s.id === dialog.solve.id)}
          precision={precision}
          onUpdate={data.updateSolve}
          onDelete={data.deleteSolve}
          onClose={() => setDialog(null)}
        />
      )}
    </div>
  )
}
