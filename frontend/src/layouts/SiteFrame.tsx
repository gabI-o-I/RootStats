import { useEffect, useRef, type ReactNode } from 'react'
import { Link, NavLink, useLocation } from 'react-router'

const publicLinks = [
  { to: '/', label: 'Inicio' },
  { to: '/statistics', label: 'Estadísticas' },
  { to: '/players', label: 'Jugadores' },
  { to: '/games', label: 'Historial' },
]

export function SiteFrame({ account, children }: { account: ReactNode; children: ReactNode }) {
  const main = useRef<HTMLElement>(null)
  const { pathname } = useLocation()
  const previousPath = useRef(pathname)

  useEffect(() => {
    if (previousPath.current !== pathname) {
      window.scrollTo(0, 0)
      main.current?.focus({ preventScroll: true })
      previousPath.current = pathname
    }
  }, [pathname])

  return (
    <div className="site">
      <a className="skip-link" href="#main-content">Saltar al contenido</a>
      <header className="site-header">
        <div className="container header-inner">
          <Link className="brand" to="/" aria-label="Root, inicio">
            <strong>ROOT</strong><span> / Crónicas</span>
          </Link>
          <nav className="public-navigation" aria-label="Principal">
            {publicLinks.map(({ to, label }) => <NavLink key={to} to={to} end={to === '/'}>{label}</NavLink>)}
          </nav>
          <div className="account-navigation">{account}</div>
        </div>
      </header>
      <main id="main-content" className="container site-content" tabIndex={-1} ref={main}>
        {children}
      </main>
      <footer className="container site-footer">
        <span>Root / Crónicas del Bosque</span>
        <span>Archivo personal de partidas · Proyecto no oficial</span>
      </footer>
    </div>
  )
}
