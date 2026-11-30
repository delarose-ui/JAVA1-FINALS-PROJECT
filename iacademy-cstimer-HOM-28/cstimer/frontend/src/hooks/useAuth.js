import { createContext, useContext } from 'react'

export const AuthContext = createContext(null)

/** Auth state for components: { token, user, loading, signIn(token), signOut() }. Must be used inside <AuthProvider>. */
export function useAuth() {
  const value = useContext(AuthContext)
  if (!value) throw new Error('useAuth must be used inside <AuthProvider>')
  return value
}
