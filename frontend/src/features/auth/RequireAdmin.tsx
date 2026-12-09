import type { ReactNode } from 'react'
import { Navigate } from 'react-router'
import type { Session } from '../../lib/auth'

export function RequireAdmin({ session, unavailable, retry, children }: {
  session: Session | undefined
  unavailable: boolean
  retry: () => void
  children: ReactNode
}) {
  if (unavailable) {
    return (
      <>
        <p role="alert">No se pudo comprobar la sesión.</p>
        <button type="button" onClick={retry}>Reintentar</button>
      </>
    )
  }
  if (!session) return <p role="status">Comprobando sesión…</p>
  if (!session.authenticated) return <Navigate to="/login" replace />
  if (session.role !== 'ADMIN') return <p role="alert">No tienes acceso a la administración.</p>
  return children
}
