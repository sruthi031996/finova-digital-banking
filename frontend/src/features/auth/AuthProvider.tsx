import { useCallback, useEffect, useRef, useState, type ReactNode } from 'react'
import { useQueryClient } from '@tanstack/react-query'
import { toast } from 'sonner'
import { api } from '@/api/client'
import { AuthContext, type Session } from './session'
export function AuthProvider({ children }: { children: ReactNode }) {
  const [session, setSession] = useState<Session | null>(null)
  const current = useRef<Session | null>(null)
  const pending = useRef<Promise<Session> | null>(null)
  const queryClient = useQueryClient()
  const signIn = useCallback((next: Session) => {
    current.current = next
    setSession(next)
    queryClient.clear()
  }, [queryClient])
  const clear = useCallback(() => {
    current.current = null
    setSession(null)
    queryClient.clear()
  }, [queryClient])
  const signOut = useCallback(async () => {
    const old = current.current
    const refresh = pending.current
    clear()
    if (!old) return
    try {
      const latest = refresh ? await refresh.catch(() => old) : old
      await api.post('/auth/logout', { refreshToken: latest.refreshToken }, { headers: { Authorization: `Bearer ${latest.accessToken}` } })
    } catch { toast.warning('Signed out locally. Server session revocation could not be confirmed.') }
  }, [clear])
  useEffect(() => {
    if (!session) return
    const timer = window.setTimeout(() => {
      const old = current.current
      if (old !== session) return
      const request = api.post<{ data: Session }>('/auth/refresh', { refreshToken: old.refreshToken }).then(r => r.data.data)
      pending.current = request
      void request.then(next => {
        if (current.current === old) { current.current = next; setSession(next) }
      }).catch(() => {
        if (current.current === old) { clear(); toast.error('Session expired. Please sign in again.') }
      }).finally(() => { if (pending.current === request) pending.current = null })
    }, Math.max(1000, (session.expiresIn - 60) * 1000))
    return () => window.clearTimeout(timer)
  }, [session, clear])
  return <AuthContext.Provider value={{ session, signIn, signOut }}>{children}</AuthContext.Provider>
}
