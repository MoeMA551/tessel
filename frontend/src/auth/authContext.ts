import { createContext } from 'react'
import type { Me, Role } from '../api.ts'

export type AuthState = {
  user: Me | null
  loading: boolean
  login: (email: string, password: string) => Promise<Me>
  logout: () => Promise<void>
}

export const AuthContext = createContext<AuthState | null>(null)

/** Where each role lands after logging in. */
export function homePath(role: Role): string {
  return role === 'MANAGER' ? '/manager' : '/employee'
}
