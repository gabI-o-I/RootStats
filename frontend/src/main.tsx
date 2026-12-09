import { StrictMode, useEffect, useState } from 'react'
import { createRoot } from 'react-dom/client'
import { BrowserRouter, Link, Route, Routes, useLocation } from 'react-router'
import { AdminHome } from './features/auth/AdminHome'
import { LoginPage } from './features/auth/LoginPage'
import { RequireAdmin } from './features/auth/RequireAdmin'
import { getSession, type Session } from './lib/auth'
import { getJson } from './lib/http'
import './styles.css'

function Home() {
  const [status, setStatus] = useState('Conectando con el servidor…')

  useEffect(() => {
    const controller = new AbortController()

    getJson('/health', controller.signal)
      .then((body) => {
        if (controller.signal.aborted) return
        const healthy = typeof body === 'object' && body !== null
          && 'status' in body && body.status === 'UP'
        setStatus(healthy ? 'Servidor disponible' : 'Servidor no disponible')
      })
      .catch(() => {
        if (!controller.signal.aborted) setStatus('Servidor no disponible')
      })

    return () => controller.abort()
  }, [])

  return <p role="status">{status}</p>
}

type SessionCheck =
  | { path: string; session: Session; unavailable: false }
  | { path: string; session?: undefined; unavailable: true }

function App() {
  const { pathname } = useLocation()
  const [check, setCheck] = useState<SessionCheck>()
  const [retryCount, setRetryCount] = useState(0)

  useEffect(() => {
    let active: AbortController | undefined

    function verify() {
      active?.abort()
      const controller = new AbortController()
      active = controller
      getSession(controller.signal)
        .then((session) => {
          if (!controller.signal.aborted) setCheck({ path: pathname, session, unavailable: false })
        })
        .catch(() => {
          if (!controller.signal.aborted) setCheck({ path: pathname, unavailable: true })
        })
    }

    verify()
    window.addEventListener('focus', verify)
    return () => {
      active?.abort()
      window.removeEventListener('focus', verify)
    }
  }, [pathname, retryCount])

  const current = check?.path === pathname ? check : undefined
  const session = current?.session
  const isAdmin = session?.authenticated === true && session.role === 'ADMIN'

  return (
    <main>
      <h1>Root — Crónicas del Bosque</h1>
      <nav aria-label="Principal">
        <Link to="/">Inicio</Link>{' '}
        {isAdmin
          ? <Link to="/admin">Administración</Link>
          : <Link to="/login">Iniciar sesión</Link>}
      </nav>
      <Routes>
        <Route path="/" element={<Home />} />
        <Route path="/login" element={<LoginPage isAdmin={isAdmin} />} />
        <Route path="/admin" element={
          <RequireAdmin
            session={session}
            unavailable={current?.unavailable ?? false}
            retry={() => {
              setCheck(undefined)
              setRetryCount((count) => count + 1)
            }}
          >
            <AdminHome username={session?.username ?? null} />
          </RequireAdmin>
        } />
        <Route path="*" element={<p>Página no encontrada.</p>} />
      </Routes>
    </main>
  )
}

const root = document.getElementById('root')
if (!root) throw new Error('Falta el contenedor de la aplicación')

createRoot(root).render(
  <StrictMode>
    <BrowserRouter><App /></BrowserRouter>
  </StrictMode>,
)
