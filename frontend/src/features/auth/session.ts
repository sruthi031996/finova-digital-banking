import { createContext, useContext } from 'react'
export type User = { id: string; customerId: string | null; email: string; roles: ('CUSTOMER' | 'BANKER' | 'ADMIN')[]; enabled: boolean; createdAt: string }
export type Session = { accessToken: string; refreshToken: string; tokenType: string; expiresIn: number; user: User }
export const AuthContext = createContext<{ session: Session | null; signIn: (session: Session) => void; signOut: () => Promise<void> } | null>(null)
export function useAuth() {
  const value = useContext(AuthContext)
  if (!value) throw new Error('AuthProvider is missing')
  return value
}
