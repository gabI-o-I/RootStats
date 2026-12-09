import { useQueryClient } from '@tanstack/react-query'
import { useRef, useState, type RefObject } from 'react'
import { NavLink, Outlet, useNavigate } from 'react-router'
import { logout } from '../lib/auth'
import { SiteFrame } from './SiteFrame'

const links = [
  { to: '/admin', label: 'Panel', end: true },
  { to: '/admin/games', label: 'Partidas' },
  { to: '/admin/players', label: 'Jugadores' },
  { to: '/admin/catalogs', label: 'Catálogos' },
]

export type BeforeSignOut = RefObject<(() => false | (() => void)) | null>

export function AdminLayout({ username }: { username: string | null }) {
  const navigate = useNavigate()
  const queryClient = useQueryClient()
  const [pending, setPending] = useState(false)
  const [error, setError] = useState('')
  const beforeSignOut: BeforeSignOut = useRef(null)

  async function signOut() {
    const restoreGuard = beforeSignOut.current?.()
    if (restoreGuard === false) return
    setError('')
    setPending(true)
    try {
      await logout()
      queryClient.removeQueries({ queryKey: ['admin'] })
      await navigate('/', { replace: true })
    } catch {
      restoreGuard?.()
      setError('No se pudo cerrar la sesión. Vuelve a intentarlo.')
    } finally {
      setPending(false)
    }
  }

  return (
    <SiteFrame account={
      <button className="button button--secondary" type="button" disabled={pending} onClick={() => void signOut()}>
        {pending ? 'Cerrando sesión…' : 'Cerrar sesión'}
      </button>
    }>
      <div className="admin-layout">
        <aside className="card admin-menu">
          <p className="admin-account"><strong>Administración</strong><span>{username}</span></p>
          <nav aria-label="Administración">
            {links.map(({ to, label, end }) => <NavLink key={to} to={to} end={end}>{label}</NavLink>)}
          </nav>
        </aside>
        <div className="page-stack">
          {error && <p className="inline-error" role="alert">{error}</p>}
          <Outlet context={beforeSignOut} />
        </div>
      </div>
    </SiteFrame>
  )
}
