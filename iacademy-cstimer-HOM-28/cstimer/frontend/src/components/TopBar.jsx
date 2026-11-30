import SessionSelector from './SessionSelector.jsx'

/**
 * Top bar (HOM-39): app name, session selector, graph, export/import, settings and log out. While the timer is
 * held or running it fades out (csTimer's focus mode) but keeps its space, so nothing shifts.
 */
export default function TopBar({ user, data, hidden, onOpen, onDialog, onLogout }) {
  return (
    <header className={`topbar${hidden ? ' focus-hidden' : ''}`} aria-hidden={hidden || undefined}>
      <span className="topbar-title">csTimer <small>3x3</small></span>
      {data && data.sessions.length > 0 && (
        <SessionSelector
          sessions={data.sessions}
          activeId={data.activeId}
          onSwitch={data.switchSession}
          onCreate={data.createSession}
          onRename={data.renameSession}
          onDelete={data.deleteSession}
          onReset={data.resetSession}
          onDialog={onDialog}
        />
      )}
      <nav className="topbar-actions" aria-label="Tools">
        <button type="button" onClick={() => onOpen('graph')} aria-label="Graph" title="Graph">📈</button>
        <button type="button" onClick={() => onOpen('transfer')} aria-label="Export and import" title="Export / import">⇅</button>
        <button type="button" onClick={() => onOpen('settings')} aria-label="Settings" title="Settings">⚙</button>
        <span className="topbar-user">{user ? `${user.firstName} ${user.lastName}` : ''}</span>
        <button type="button" onClick={onLogout}>Log out</button>
      </nav>
    </header>
  )
}
