import { useCallback, useEffect, useMemo, useState, type ReactNode } from 'react'
import * as api from '../api.ts'
import type { Me } from '../api.ts'
import { AuthContext } from './authContext.ts'

/** Asks the server "who am I?" once on load, then keeps the answer for every page. */
export function AuthProvider({ children }: { children: ReactNode }) {
  const [user, setUser] = useState<Me | null>(null)
  const [loading, setLoading] = useState(true)

  useEffect(() => {
    let ignore = false
    api
      .fetchMe()
      .catch(() => null)
      .then((me) => {
        if (ignore) return
        setUser(me)
        setLoading(false)
      })
    return () => {
      ignore = true
    }
  }, [])

  const login = useCallback(async (email: string, password: string) => {
    const me = await api.login(email, password)
    setUser(me)
    return me
  }, [])

  const logout = useCallback(async () => {
    await api.logout()
    setUser(null)
  }, [])

  const value = useMemo(() => ({ user, loading, login, logout }), [user, loading, login, logout])

  return <AuthContext.Provider value={value}>{children}</AuthContext.Provider>
}
