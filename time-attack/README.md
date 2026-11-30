# Time Attack mode

Copy the files in `src/` over the same paths in `cstimer/frontend/src/` (same folder layout), then:

    cd cstimer/frontend && npm test && npm run dev

New files: timer/timeAttack.js (+test), components/WatermelonFuse.jsx, TimeAttackPanel.jsx, LostOverlay.jsx
Changed files: timerMachine.js (+test, new ABORT event), TimerController.js, useTimer.js, TimerDisplay.jsx, TimerPage.jsx, index.css

How it works: pick "Time Attack" in the mode toggle. Tiers Sub-60, 50, 40, 30, 20, 10 (next tier unlocks when the one
before is cleared, saved in localStorage). The digits count down from the tier limit while the watermelon's fuse burns
down beside the timer. Stop in time (with +2/DNF counted) to clear the tier. If the countdown hits zero, the solve is
discarded (not saved), the watermelon bursts and a juice splash covers the screen with a "You lost!" card.
