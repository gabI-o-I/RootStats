import { Navigate, Outlet, useLocation } from 'react-router'
import { Card, ContentState } from '../../components/ui'
import { SiteFrame } from '../../layouts/SiteFrame'
import type { Session } from '../../lib/auth'

export function RequireAdmin({ session, unavailable, retry }: {
  session: Session | undefined
  unavailable: boolean
  retry: () => void
}) {
  const { pathname, search, hash } = useLocation()

  if (unavailable) {
    return (
      <SiteFrame account={null}>
        <Card>
          <ContentState kind="error" message="No se pudo comprobar la sesión."
            action={<button className="button button--secondary" type="button" onClick={retry}>Reintentar</button>} />
        </Card>
      </SiteFrame>
    )
  }
  if (!session) return <SiteFrame account={null}>
    <Card><ContentState kind="loading" message="Comprobando sesión…" /></Card>
  </SiteFrame>
  if (!session.authenticated) {
    const params = new URLSearchParams({ returnTo: `${pathname}${search}${hash}` })
    return <Navigate to={`/login?${params}`} replace />
  }
  if (session.role !== 'ADMIN') return <SiteFrame account={null}>
    <Card><ContentState kind="error" message="No tienes acceso a la administración." /></Card>
  </SiteFrame>
  return <Outlet />
}
