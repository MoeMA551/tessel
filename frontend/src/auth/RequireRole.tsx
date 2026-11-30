import type { ReactNode } from 'react'
import { Navigate } from 'react-router'
import type { Role } from '../api.ts'
import { homePath } from './authContext.ts'
import { useAuth } from './useAuth.ts'

/**
 * Shows the page only to the right role.
 * Not logged in -> login page. Wrong role -> their own home.
 * (The server checks roles too; this only keeps people out of screens they can't use.)
 */
export function RequireRole({ role, children }: { role: Role; children: ReactNode }) {
  const { user } = useAuth()
  if (!user) return <Navigate to="/login" replace />
  if (user.role !== role) return <Navigate to={homePath(user.role)} replace />
  return children
}
