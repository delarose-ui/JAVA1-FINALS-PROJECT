// @vitest-environment jsdom
import { afterEach, beforeEach, describe, expect, it, vi } from 'vitest'
import { act, cleanup, render, screen, waitFor } from '@testing-library/react'
import { MemoryRouter, Route, Routes, useLocation } from 'react-router-dom'
import AuthProvider, { SESSION_EXPIRED_MESSAGE } from './AuthProvider.jsx'
import ProtectedRoute from './ProtectedRoute.jsx'
import { request } from '../api/client.js'
import { TOKEN_KEY } from '../utils/tokenStorage.js'
import { useAuth } from '../hooks/useAuth.js'

function LoginStub() {
  const location = useLocation()
  return <p>login page {location.state?.message}</p>
}

function Secret() {
  const { user } = useAuth()
  return <p>secret for {user?.email}</p>
}

function renderApp(path = '/') {
  return render(
    <MemoryRouter initialEntries={[path]}>
      <AuthProvider>
        <Routes>
          <Route path="/login" element={<LoginStub />} />
          <Route element={<ProtectedRoute />}>
            <Route path="/" element={<Secret />} />
          </Route>
        </Routes>
      </AuthProvider>
    </MemoryRouter>,
  )
}

function jsonResponse(status, body) {
  return Promise.resolve(new Response(JSON.stringify(body), { status, headers: { 'Content-Type': 'application/json' } }))
}

beforeEach(() => localStorage.clear())
afterEach(() => {
  cleanup()
  vi.unstubAllGlobals()
})

describe('auth guard (HOM-17, tested in HOM-41)', () => {
  it('sends logged-out users to /login', async () => {
    vi.stubGlobal('fetch', vi.fn())
    renderApp('/')
    expect(await screen.findByText(/login page/)).toBeTruthy()
    expect(fetch).not.toHaveBeenCalled()
  })

  it('shows the page to a logged-in user', async () => {
    localStorage.setItem(TOKEN_KEY, 'good-token')
    vi.stubGlobal('fetch', vi.fn(() => jsonResponse(200, { id: 1, firstName: 'A', lastName: 'B', email: 'a@b.c' })))
    renderApp('/')
    expect(await screen.findByText('secret for a@b.c')).toBeTruthy()
    expect(fetch.mock.calls[0][1].headers.Authorization).toBe('Bearer good-token')
  })

  it('a 401 clears the token and the user and redirects with the expired message', async () => {
    localStorage.setItem(TOKEN_KEY, 'good-token')
    const fetchMock = vi.fn(() => jsonResponse(200, { id: 1, firstName: 'A', lastName: 'B', email: 'a@b.c' }))
    vi.stubGlobal('fetch', fetchMock)
    renderApp('/')
    await screen.findByText('secret for a@b.c')
    fetchMock.mockImplementation(() => jsonResponse(401, { status: 401, message: 'A valid Bearer token is required' }))
    await act(async () => {
      await expect(request('/api/sessions')).rejects.toMatchObject({ status: 401 })
    })
    await waitFor(() => expect(screen.getByText(`login page ${SESSION_EXPIRED_MESSAGE}`)).toBeTruthy())
    expect(localStorage.getItem(TOKEN_KEY)).toBeNull()
  })

  it('an expired token on page load also ends at /login', async () => {
    localStorage.setItem(TOKEN_KEY, 'expired-token')
    vi.stubGlobal('fetch', vi.fn(() => jsonResponse(401, { status: 401, message: 'expired' })))
    renderApp('/')
    expect(await screen.findByText(`login page ${SESSION_EXPIRED_MESSAGE}`)).toBeTruthy()
    expect(localStorage.getItem(TOKEN_KEY)).toBeNull()
  })
})
