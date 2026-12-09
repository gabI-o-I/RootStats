import { Link, Outlet } from 'react-router'
import { SiteFrame } from './SiteFrame'

export function PublicLayout({ isAdmin }: { isAdmin: boolean }) {
  return (
    <SiteFrame account={
      isAdmin
        ? <Link className="button button--primary" to="/admin">Administración</Link>
        : <Link className="button button--primary" to="/login">Iniciar sesión</Link>
    }>
      <Outlet />
    </SiteFrame>
  )
}
