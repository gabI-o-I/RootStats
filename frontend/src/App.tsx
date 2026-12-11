import { useEffect, useState } from 'react'
import { Route, Routes, useLocation } from 'react-router'
import { AdminHome, ManageCatalogs, ManagePlayers } from './features/admin/AdminPages'
import { LoginPage } from './features/auth/LoginPage'
import { RequireAdmin } from './features/auth/RequireAdmin'
import { AdminGameDetailPage, AdminGamesPage } from './features/games/AdminGamePages'
import { GameFormPage } from './features/games/GameFormPage'
import { HomePage } from './features/public/HomePage'
import { StatisticsPage } from './features/statistics/StatisticsPage'
import { GameDetailPage, GamesPage } from './features/public/PublicGamePages'
import { NotFoundPage } from './components/NotFoundPage'
import { PlayerProfilePage, PlayersPage } from './features/players/PlayersPages'
import { AdminLayout } from './layouts/AdminLayout'
import { PublicLayout } from './layouts/PublicLayout'
import { getSession, type Session } from './lib/auth'

type SessionCheck =
  | { path: string; session: Session; unavailable: false }
  | { path: string; session?: undefined; unavailable: true }

function useSessionCheck(pathname: string) {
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

  return {
    current: check?.path === pathname ? check : undefined,
    retry: () => {
      setCheck(undefined)
      setRetryCount((count) => count + 1)
    },
  }
}

export function App() {
  const { pathname } = useLocation()
  const { current, retry } = useSessionCheck(pathname)
  const session = current?.session
  const isAdmin = session?.authenticated === true && session.role === 'ADMIN'

  return (
    <Routes>
      <Route element={<PublicLayout isAdmin={isAdmin} />}>
        <Route index element={<HomePage />} />
        <Route path="statistics" element={<StatisticsPage />} />
        <Route path="games" element={<GamesPage />} />
        <Route path="games/:gameId" element={<GameDetailPage />} />
        <Route path="players" element={<PlayersPage />} />
        <Route path="players/:playerId" element={<PlayerProfilePage />} />
        <Route path="login" element={<LoginPage isAdmin={isAdmin} />} />
        <Route path="*" element={<NotFoundPage />} />
      </Route>
      <Route path="admin" element={
        <RequireAdmin session={session} unavailable={current?.unavailable ?? false} retry={retry} />
      }>
        <Route element={<AdminLayout username={session?.username ?? null} />}>
          <Route index element={<AdminHome />} />
          <Route path="games" element={<AdminGamesPage />} />
          <Route path="games/new" element={<GameFormPage />} />
          <Route path="games/:gameId" element={<AdminGameDetailPage />} />
          <Route path="games/:gameId/edit" element={<GameFormPage editing />} />
          <Route path="players" element={<ManagePlayers />} />
          <Route path="catalogs" element={<ManageCatalogs />} />
          <Route path="*" element={<NotFoundPage back={{ to: '/admin', label: 'Volver al panel' }} />} />
        </Route>
      </Route>
    </Routes>
  )
}
