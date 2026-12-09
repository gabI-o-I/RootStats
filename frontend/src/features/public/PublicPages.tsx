import { Link, useParams } from 'react-router'
import playersHeading from '../../assets/players-heading.svg'
import { Card, ContentState, Metrics, PageHeader } from '../../components/ui'

const profileMetrics = ['Partidas jugadas', 'Victorias', 'Win rate', 'Average score']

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
