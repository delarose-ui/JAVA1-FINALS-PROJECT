// Time Attack: beat a countdown. Pick a tier ("Sub-60" = finish in under 60 seconds); the timer counts DOWN
// from the tier's limit. Stop the timer before it reaches zero to clear the tier and unlock the next one.
// If it reaches zero first, the watermelon's fuse has burned out and you lose.
//
// Pure functions only (no React, no clock), like timerMachine.js, so they are easy to unit test.

export const TIERS = Object.freeze([60, 50, 40, 30, 20, 10])
export const FIRST_TIER = TIERS[0]

const STORAGE_KEY = 'cstimer.timeAttack'

export const tierLabel = (tier) => `Sub-${tier}`
export const tierMs = (tier) => tier * 1000

/** Milliseconds left on the countdown after `elapsedMs` of solving. Never below 0. */
export function remainingMs(tier, elapsedMs) {
  return Math.max(0, tierMs(tier) - elapsedMs)
}

/** True once the countdown has hit zero. */
export function isExpired(tier, elapsedMs) {
  return elapsedMs >= tierMs(tier)
}

/** How much of the fuse has burned, from 0 (fresh) to 1 (gone). */
export function fuseFraction(tier, elapsedMs) {
  if (elapsedMs <= 0) return 0
  return Math.min(1, elapsedMs / tierMs(tier))
}

/**
 * Did a finished solve clear the tier? The penalty counts: +2 adds two seconds, a DNF never clears a tier.
 * "Sub-N" means strictly under N seconds.
 */
export function clearsTier(tier, { timeMs, penalty }) {
  if (penalty === 'DNF') return false
  const effective = penalty === 'PLUS_TWO' ? timeMs + 2000 : timeMs
  return effective < tierMs(tier)
}

/** The next (harder) tier, or null after Sub-10. */
export function nextTier(tier) {
  const index = TIERS.indexOf(tier)
  return index >= 0 && index < TIERS.length - 1 ? TIERS[index + 1] : null
}

/** Sub-60 is always open; every other tier opens when the tier before it has been cleared. */
export function isUnlocked(tier, cleared) {
  const index = TIERS.indexOf(tier)
  if (index < 0) return false
  return index === 0 || cleared.includes(TIERS[index - 1])
}

/** Progress is { tier, cleared: [60, 50, ...] }. Anything unreadable falls back to a fresh start. */
export function loadProgress(storage = globalThis.localStorage) {
  const fresh = { tier: FIRST_TIER, cleared: [] }
  try {
    const parsed = JSON.parse(storage.getItem(STORAGE_KEY))
    if (!parsed || !Array.isArray(parsed.cleared)) return fresh
    const cleared = TIERS.filter((t) => parsed.cleared.includes(t))
    const tier = TIERS.includes(parsed.tier) && isUnlocked(parsed.tier, cleared) ? parsed.tier : FIRST_TIER
    return { tier, cleared }
  } catch {
    return fresh
  }
}

export function saveProgress(progress, storage = globalThis.localStorage) {
  try {
    storage.setItem(STORAGE_KEY, JSON.stringify(progress))
  } catch {
    /* not remembered */
  }
}

/** Progress after clearing `tier`: it is marked cleared and the next tier becomes the selected one. */
export function withClear(progress, tier) {
  const cleared = progress.cleared.includes(tier) ? progress.cleared : [...progress.cleared, tier]
  return { tier: nextTier(tier) ?? tier, cleared }
}
