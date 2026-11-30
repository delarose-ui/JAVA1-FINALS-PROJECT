import { Outlet } from 'react-router-dom'

/**
 * Layout of every logged-in page. The timer page draws its own top bar (HOM-39), because the bar holds the
 * session selector and has to fade out while the timer runs.
 */
export default function AppLayout() {
  return <Outlet />
}
