import { useQuery } from '@tanstack/react-query'
import { Link, useParams } from 'react-router'
import playersHeading from '../../assets/players-heading.svg'
import { Card, ContentState, Metrics, PageHeader } from '../../components/ui'
import { catalogQuery } from '../catalogs/queries'

const homeMetrics = ['Partidas registradas', 'Jugadores', 'Facciones jugadas', 'Tiempo en mesa']
const statsMetrics = ['Total de partidas', 'Duración media', 'Puntuación ganadora', 'Jugadores por partida']
const profileMetrics = ['Partidas jugadas', 'Victorias', 'Win rate', 'Average score']

function LatestGames() {
  return (
    <Card>
      <div className="section-heading">
        <h2>Últimas partidas</h2>
        <Link to="/games">Ver historial completo →</Link>
      </div>
      <ContentState kind="empty" message="Las partidas registradas aparecerán aquí cuando el historial esté disponible." />
    </Card>
  )
}

function CatalogOverview() {
  const catalog = useQuery(catalogQuery)

  return (
    <aside className="hero-aside" aria-labelledby="catalog-overview">
      <h2 id="catalog-overview">Catálogo del bosque</h2>
      {catalog.isPending && <ContentState kind="loading" message="Cargando catálogo…" />}
      {catalog.isError && <ContentState kind="error" message="No se pudo cargar el catálogo."
        action={<button className="button button--hero-secondary" type="button"
          onClick={() => void catalog.refetch()}>Reintentar</button>} />}
      {catalog.isSuccess && (
        <dl className="hero-counts">
          <div><dt>Facciones activas</dt><dd>{catalog.data.factions.length}</dd></div>
          <div><dt>Mapas activos</dt><dd>{catalog.data.maps.length}</dd></div>
        </dl>
      )}
    </aside>
  )
}

export function HomePage() {
  return (
    <div className="page-stack">
      <section className="hero">
        <div className="hero-copy">
          <h1>Cada partida,<br /> una historia.</h1>
          <p>Registra conquistas, revive rivalidades y descubre quién domina el bosque.</p>
          <div className="hero-actions">
            <Link className="button button--hero" to="/statistics">Explorar estadísticas</Link>
            <Link className="button button--hero-secondary" to="/players">Ver jugadores →</Link>
          </div>
        </div>
        <CatalogOverview />
      </section>
      <Metrics items={homeMetrics.map((label) => ({ label }))} />
      <LatestGames />
    </div>
  )
}

export function StatisticsPage() {
  return (
    <div className="page-stack">
      <PageHeader title="Estadísticas" description="Consulta el historial y el rendimiento de las facciones." />
      <Metrics items={statsMetrics.map((label) => ({ label }))} />
      <div className="card-grid">
        <Card><h2>Victorias por facción</h2>
          <ContentState kind="empty" message="Disponible cuando se incorporen las estadísticas." />
        </Card>
        <Card><h2>Actividad mensual</h2>
          <ContentState kind="empty" message="Disponible cuando se incorporen las estadísticas." />
        </Card>
      </div>
      <LatestGames />
    </div>
  )
}

export function PlayersPage() {
  return (
    <div className="page-stack">
      <PageHeader title={<img className="players-heading" src={playersHeading} alt="Jugadores" width={226.113} height={41.5} />}
        description="Compara el rendimiento y las facciones favoritas de la mesa." />
      <Card><ContentState kind="empty" message="El listado público de jugadores aún no está disponible." /></Card>
    </div>
  )
}

export function PlayerProfilePage() {
  const { playerId } = useParams()
  if (!validId(playerId)) return <NotFoundPage back={{ to: '/players', label: 'Volver a jugadores' }} />
  return (
    <div className="page-stack">
      <PageHeader title="Perfil de jugador" back={{ to: '/players', label: 'Volver a jugadores' }} />
      <Metrics items={profileMetrics.map((label) => ({ label }))} />
      <Card>
        <h2>Rendimiento por facción</h2>
        <ContentState kind="empty" message="Los perfiles mostrarán el rendimiento por facción cuando estén disponibles." />
      </Card>
    </div>
  )
}

export function GamesPage() {
  return (
    <div className="page-stack">
      <PageHeader title="Historial" description="Consulta las partidas registradas y sus resultados." />
      <Card><ContentState kind="empty" message="El historial de partidas aún no está disponible." /></Card>
    </div>
  )
}

export function GameDetailPage() {
  const { gameId } = useParams()
  if (!validId(gameId)) return <NotFoundPage back={{ to: '/games', label: 'Volver al historial' }} />
  return (
    <div className="page-stack">
      <PageHeader title="Detalle de partida" back={{ to: '/games', label: 'Volver al historial' }} />
      <Card><ContentState kind="empty" message="El detalle de las partidas estará disponible con el historial." /></Card>
    </div>
  )
}

export function NotFoundPage({ back = { to: '/', label: 'Volver al inicio' } }: {
  back?: { to: string; label: string }
}) {
  return (
    <Card>
      <PageHeader title="Página no encontrada" />
      <p className="muted">Comprueba la dirección o vuelve a una sección del sitio.</p>
      <Link className="button button--primary" to={back.to}>{back.label}</Link>
    </Card>
  )
}

function validId(value: string | undefined) {
  return value !== undefined && /^[1-9][0-9]*$/.test(value) && Number.isSafeInteger(Number(value))
}
