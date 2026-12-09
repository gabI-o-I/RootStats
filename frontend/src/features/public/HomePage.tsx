import { useQuery } from '@tanstack/react-query'
import { Link } from 'react-router'
import { Card, ContentState, Metrics, PageHeader } from '../../components/ui'
import { gameDate, type GameSummary } from '../games/api'
import { homeQuery } from '../games/publicApi'
import { GamesTable, Winners } from './PublicGamePages'
import { QueryError } from '../../components/QueryError'

const numbers = new Intl.NumberFormat('es-PE', { maximumFractionDigits: 2 })

function formatMinutes(minutes: number) {
  const hours = Math.floor(minutes / 60)
  const remainder = minutes % 60
  if (!hours) return `${remainder} min`
  return remainder ? `${hours} h ${remainder} min` : `${hours} h`
}

function RecentGames({ games }: { games: GameSummary[] }) {
  return (
    <Card>
      <div className="section-heading">
        <h2>Últimas partidas</h2>
        <Link to="/games">Ver historial completo →</Link>
      </div>
      <GamesTable rows={games} label="Últimas partidas" />
    </Card>
  )
}

export function HomePage() {
  const home = useQuery(homeQuery)
  const latest = home.data?.latestGames[0]
  const overview = home.data?.overview

  return (
    <div className="page-stack">
      <section className="hero">
        <div className="hero-copy">
          <h1>Cada partida,<br /> una historia.</h1>
          <p>Registra conquistas, revive rivalidades y descubre quién domina el bosque.</p>
          <div className="hero-actions">
            <Link className="button button--hero" to="/games">Ver historial</Link>
            <Link className="button button--hero-secondary" to="/players">Ver jugadores →</Link>
          </div>
        </div>
        <aside className="hero-aside recent-hero" aria-labelledby="recent-hero-heading">
          <p className="recent-label" id="recent-hero-heading">Última partida</p>
          {home.isPending && <ContentState kind="loading" message="Cargando partidas…" />}
          {home.isError && <ContentState kind="error" message="No se pudo cargar el inicio."
            action={<button className="button button--hero-secondary" type="button" onClick={() => void home.refetch()}>Reintentar</button>} />}
          {home.isSuccess && (latest
            ? <>
                <h2><Link to={`/games/${latest.id}`}>{latest.map.name}</Link></h2>
                <p className="recent-meta">{gameDate(latest.playedOn)} · {latest.participantCount} participantes
                  {latest.durationMinutes === null ? '' : ` · ${latest.durationMinutes} min`}</p>
                <Winners winners={latest.winners} />
              </>
            : <ContentState kind="empty" message="Aún no se han registrado partidas." />)}
        </aside>
      </section>
      <Metrics items={[
        { label: 'Partidas registradas', value: overview && numbers.format(overview.games) },
        { label: 'Jugadores', value: overview && numbers.format(overview.uniquePlayers) },
        { label: 'Facciones jugadas', value: overview && numbers.format(overview.usedFactions) },
        { label: 'Tiempo registrado', value: overview && overview.timedGames > 0 ? formatMinutes(overview.totalMinutes) : undefined },
      ]} />
      {!!home.data?.latestGames.length && <RecentGames games={home.data.latestGames} />}
    </div>
  )
}

export function StatisticsPage() {
  const home = useQuery(homeQuery)
  const overview = home.data?.overview
  function metric(value: number | null | undefined, unit = '') {
    return value === null || value === undefined ? undefined : numbers.format(value) + unit
  }

  return (
    <div className="page-stack">
      <PageHeader title="Estadísticas" description="Consulta el historial y el rendimiento de las facciones." />
      {home.isError && <Card><QueryError error={home.error} message="No se pudo cargar el resumen."
        retry={() => void home.refetch()} /></Card>}
      <Metrics items={[
        { label: 'Total de partidas', value: metric(overview?.games) },
        { label: 'Duración media', value: metric(overview?.averageDuration, ' min') },
        { label: 'Puntuación ganadora', value: metric(overview?.averageWinningScore, ' PV') },
        { label: 'Jugadores por partida', value: metric(overview?.averagePlayers) },
      ]} />
      <div className="card-grid">
        <Card><h2>Victorias por facción</h2>
          <ContentState kind="empty" message="El desglose de victorias por facción está pendiente." />
        </Card>
        <Card><h2>Actividad mensual</h2>
          <ContentState kind="empty" message="La serie mensual de partidas está pendiente." />
        </Card>
      </div>
      {!!home.data?.latestGames.length && <RecentGames games={home.data.latestGames} />}
    </div>
  )
}
