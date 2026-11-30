import { useCallback, useEffect, useRef, useState } from 'react'
import * as api from '../api/timer.js'

/**
 * Settings, sessions, the active session's solves (newest first) and its statistics, kept in sync with the
 * backend. Every change goes to the server first; the lists and stats are then refreshed so they always match
 * what is saved (HOM-26, HOM-27, HOM-30, HOM-31, HOM-33, HOM-45).
 */
export function useTimerData() {
  const [settings, setSettings] = useState(null)
  const [sessions, setSessions] = useState([])
  const [activeId, setActiveId] = useState(null)
  const [solves, setSolves] = useState([])
  const [hasMore, setHasMore] = useState(false)
  const [stats, setStats] = useState(null)
  const [loadError, setLoadError] = useState(null)
  const [revision, setRevision] = useState(0) // bumps on every change, for the graph
  const settingsRef = useRef(null)
  settingsRef.current = settings
  const activeRef = useRef(null)
  activeRef.current = activeId

  const loadAll = useCallback(async () => {
    setLoadError(null)
    try {
      const [loadedSettings, loadedSessions] = await Promise.all([api.fetchSettings(), api.fetchSessions()])
      setSettings(loadedSettings)
      setSessions(loadedSessions)
      const remembered = loadedSessions.find((s) => s.id === loadedSettings.activeSessionId)
      const active = remembered ? remembered.id : loadedSessions[0]?.id ?? null
      setActiveId(active)
      if (active !== loadedSettings.activeSessionId && active !== null) {
        // Fall back to the first session and remember that choice.
        api.saveSettings({ ...loadedSettings, activeSessionId: active }).then(setSettings).catch(() => {})
      }
    } catch (error) {
      setLoadError(error.message)
    }
  }, [])

  useEffect(() => { loadAll() }, [loadAll])

  // Server down on page load: try again every 5 seconds until it answers.
  useEffect(() => {
    if (!loadError || settings) return undefined
    const retry = setTimeout(loadAll, 5000)
    return () => clearTimeout(retry)
  }, [loadAll, loadError, settings])

  const refreshStats = useCallback(async (sessionId = activeRef.current) => {
    if (sessionId === null) return
    try {
      const next = await api.fetchStats(sessionId)
      if (activeRef.current === sessionId) setStats(next)
    } catch {
      // The panel keeps the last values; the next change tries again.
    }
  }, [])

  const refreshSessions = useCallback(async () => {
    try {
      setSessions(await api.fetchSessions())
    } catch {
      // Counts in the dropdown stay as they were.
    }
  }, [])

  const reloadSolves = useCallback(async (sessionId = activeRef.current) => {
    if (sessionId === null) return
    const page = await api.fetchSolves(sessionId)
    if (activeRef.current !== sessionId) return
    setSolves(page)
    setHasMore(page.length === api.SOLVE_PAGE)
  }, [])

  const changed = useCallback(() => {
    setRevision((r) => r + 1)
    refreshStats()
    refreshSessions()
  }, [refreshSessions, refreshStats])

  // Load the active session's solves and stats whenever it changes.
  useEffect(() => {
    if (activeId === null) return
    setSolves([])
    setStats(null)
    reloadSolves(activeId).catch((error) => setLoadError(error.message))
    refreshStats(activeId)
    setRevision((r) => r + 1)
  }, [activeId, refreshStats, reloadSolves])

  const loadMore = useCallback(async () => {
    const last = solves[solves.length - 1]
    if (!last) return
    const page = await api.fetchSolves(activeId, { before: last.id })
    setSolves((current) => [...current, ...page])
    setHasMore(page.length === api.SOLVE_PAGE)
  }, [activeId, solves])

  /** A solve the queue saved: show it at once (if it belongs to the session on screen), then refresh. */
  const solveSaved = useCallback((sessionId, saved) => {
    if (sessionId === activeRef.current) {
      setSolves((current) => [saved, ...current.filter((s) => s.id !== saved.id)]
        .sort((a, b) => Date.parse(b.solvedAt) - Date.parse(a.solvedAt) || b.id - a.id))
    }
    changed()
  }, [changed])

  const updateSolve = useCallback(async (id, changes) => {
    const updated = await api.updateSolve(id, changes)
    setSolves((current) => current.map((s) => (s.id === id ? updated : s)))
    changed()
    return updated
  }, [changed])

  const deleteSolve = useCallback(async (id) => {
    await api.deleteSolve(id)
    setSolves((current) => current.filter((s) => s.id !== id))
    changed()
  }, [changed])

  /** Saves the full settings object. Throws (and keeps the old values) if the server refuses. */
  const updateSettings = useCallback(async (changes) => {
    const previous = settingsRef.current
    const next = { ...previous, ...changes }
    setSettings(next)
    try {
      const saved = await api.saveSettings(next)
      setSettings(saved)
      return saved
    } catch (error) {
      setSettings(previous)
      throw error
    }
  }, [])

  const switchSession = useCallback(async (id) => {
    setActiveId(id)
    try {
      await updateSettings({ activeSessionId: id })
    } catch {
      // The switch still works for this visit; it is just not remembered.
    }
  }, [updateSettings])

  const createSession = useCallback(async (name) => {
    const created = await api.createSession(name)
    await refreshSessions()
    await switchSession(created.id)
    return created
  }, [refreshSessions, switchSession])

  const renameSession = useCallback(async (id, name) => {
    await api.renameSession(id, name)
    await refreshSessions()
  }, [refreshSessions])

  const deleteSession = useCallback(async (id) => {
    await api.deleteSession(id)
    const remaining = await api.fetchSessions()
    setSessions(remaining)
    if (id === activeRef.current) await switchSession(remaining[0].id)
  }, [switchSession])

  const resetSession = useCallback(async (id) => {
    await api.resetSession(id)
    if (id === activeRef.current) {
      setSolves([])
      setHasMore(false)
    }
    changed()
  }, [changed])

  const afterImport = useCallback(async () => {
    await reloadSolves()
    changed()
  }, [changed, reloadSolves])

  return {
    settings, sessions, activeId, solves, hasMore, stats, loadError, revision,
    reload: loadAll, loadMore, solveSaved, updateSolve, deleteSolve, updateSettings,
    switchSession, createSession, renameSession, deleteSession, resetSession, afterImport,
  }
}
