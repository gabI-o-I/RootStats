import { useQuery, useQueryClient } from '@tanstack/react-query'
import { useState, type FormEvent } from 'react'
import { Link, useLocation, useParams, useSearchParams } from 'react-router'
import { DataTable } from '../../components/DataTable'
import { Pagination } from '../../components/Pagination'
import { Card, ContentState, PageHeader } from '../../components/ui'
import { writeJson } from '../../lib/auth'
import { HttpError } from '../../lib/http'
import { readPage } from '../../lib/pagination'
import { NotFoundPage } from '../public/PublicPages'
import {
  gameAuditQuery, gameDate, gameKeys, gameQuery, gamesQuery, scoreLabels, setupLabels, victoryLabels,
  type AdminGame, type GameStatus, type GameWarning,
} from './api'
import { publicHistoryKey } from './publicApi'

const pageSize = 20
const gameBack = { to: '/admin/games', label: 'Volver a partidas' }
const auditLabels = { CREATED: 'Registrada', UPDATED: 'Editada', VOIDED: 'Anulada' }

function StatusBadge({ status }: { status: GameStatus }) {
  return status === 'VOIDED'
    ? <span className="badge">Anulada</span>
    : <span className="badge badge--active">Completada</span>
}

export function GameLoadError({ retry }: { retry: () => void }) {
  return <Card><ContentState kind="error" message="No se pudieron cargar los datos."
    action={<button className="button button--secondary" type="button" onClick={retry}>Reintentar</button>} />
  </Card>
}

export function adminGameId(value: string | undefined) {
  if (!value || !/^[1-9][0-9]*$/.test(value)) return 0
  const id = Number(value)
  return Number.isSafeInteger(id) ? id : 0
}

export function AdminGamesPage() {
  const [params, setParams] = useSearchParams()
  const page = readPage(params.get('page'), pageSize)
  const includeVoided = params.get('includeVoided') === 'true'
  const games = useQuery(gamesQuery(page, pageSize, includeVoided))

  return (
    <>
      <PageHeader title="Partidas" />
      <div className="row-actions">
        <Link className="button button--primary" to="/admin/games/new">Registrar partida</Link>
        <label className="check-field">
          <input type="checkbox" checked={includeVoided} onChange={(event) => {
            const next = new URLSearchParams(params)
            next.delete('page')
            if (event.target.checked) next.set('includeVoided', 'true')
            else next.delete('includeVoided')
            setParams(next)
          }} />
          Mostrar anuladas
        </label>
      </div>
      {games.isPending && <Card><ContentState kind="loading" message="Cargando partidas…" /></Card>}
      {games.isError && <GameLoadError retry={() => void games.refetch()} />}
      {games.isSuccess && <Card>
        {games.data.items.length === 0
          ? <ContentState kind="empty" message="No hay partidas en este listado." />
          : <DataTable label="Partidas registradas" rows={games.data.items} columns={[
              { title: 'Fecha', render: (row) => <Link to={`/admin/games/${row.id}`}>{gameDate(row.playedOn)}</Link> },
              { title: 'Mapa', render: (row) => row.map.name },
              { title: 'Participantes', render: (row) => row.participantCount },
              { title: 'Ganadores', render: (row) => row.winners.map((winner) => winner.player.displayName).join(', ') || '—' },
              { title: 'Estado', render: (row) => <StatusBadge status={row.status} /> },
            ]} />}
        <Pagination page={games.data.page} totalPages={games.data.totalPages} />
      </Card>}
    </>
  )
}

export function AdminGameDetailPage() {
  const id = adminGameId(useParams().gameId)
  const game = useQuery({ ...gameQuery(id), enabled: id > 0 })
  const location = useLocation()
  const warnings = (location.state as { warnings?: GameWarning[] } | null)?.warnings

  if (id === 0 || (game.error instanceof HttpError && game.error.status === 404)) return <NotFoundPage back={gameBack} />
  if (game.isPending) return <Card><ContentState kind="loading" message="Cargando partida…" /></Card>
  if (game.isError) return <GameLoadError retry={() => void game.refetch()} />

  const record = game.data
  const playerNames = new Map(record.participants.map((participant) => [participant.player.id, participant.player.displayName]))

  return (
    <>
      <PageHeader title={`Partida en ${record.map.name}`} description={gameDate(record.playedOn)} back={gameBack} />
      <div className="row-actions">
        <StatusBadge status={record.status} />
        {record.status === 'COMPLETED' && <Link className="button button--primary" to={`/admin/games/${id}/edit`}>Editar partida</Link>}
      </div>
      {(warnings ?? record.warnings).map((warning) => <p className="inline-warning" role="status" key={warning.code}>{warning.message}</p>)}
      <Card>
        <h2>Información general</h2>
        <dl className="record-facts">
          <div><dt>Preparación</dt><dd>{setupLabels[record.setupType]}</dd></div>
          <div><dt>Duración</dt><dd>{record.durationMinutes === null ? 'Desconocida' : `${record.durationMinutes} min`}</dd></div>
          {record.voidReason && <div><dt>Motivo de anulación</dt><dd>{record.voidReason}</dd></div>}
        </dl>
        {record.notes && <div className="record-notes"><h3>Notas administrativas</h3><p>{record.notes}</p></div>}
      </Card>
      <Card>
        <h2>Participantes y resultados</h2>
        <DataTable label="Resultados de la partida" rows={record.participants.map((row) => ({ ...row, id: row.player.id }))}
          columns={[
            { title: 'Jugador', render: (row) => row.player.displayName },
            { title: 'Facción', render: (row) => row.faction.name },
            { title: 'Asiento', render: (row) => row.seatOrder ?? '—' },
            { title: 'Puntuación', render: (row) => row.finalScore ?? scoreLabels[row.scoreStatus] },
            { title: 'Victoria', render: (row) => row.victoryMethod ? victoryLabels[row.victoryMethod] : '—' },
            { title: 'Aliado', render: (row) => row.coalitionPartnerPlayerId
                ? playerNames.get(row.coalitionPartnerPlayerId) : '—' },
          ]} />
      </Card>
      <AuditHistory id={id} />
      {record.status === 'COMPLETED' && <VoidGame game={record} />}
    </>
  )
}

function AuditHistory({ id }: { id: number }) {
  const [open, setOpen] = useState(false)
  const audit = useQuery({ ...gameAuditQuery(id), enabled: open })

  return (
    <Card>
      <details onToggle={(event) => setOpen(event.currentTarget.open)}>
        <summary>Auditoría de la partida</summary>
        {open && audit.isPending && <ContentState kind="loading" message="Cargando auditoría…" />}
        {audit.isError && <ContentState kind="error" message="No se pudo cargar la auditoría."
          action={<button type="button" className="button button--secondary" onClick={() => void audit.refetch()}>Reintentar</button>} />}
        {audit.isSuccess && <ol className="audit-list">
          {audit.data.map((event) => <li key={event.id}>
            <strong>{auditLabels[event.eventType]}</strong> · {event.actor} ·{' '}
            <time dateTime={event.occurredAt}>{new Date(event.occurredAt).toLocaleString('es-PE')}</time>
            {event.reason && <p>{event.reason}</p>}
          </li>)}
        </ol>}
      </details>
    </Card>
  )
}

function VoidGame({ game }: { game: AdminGame }) {
  const [confirming, setConfirming] = useState(false)
  const [pending, setPending] = useState(false)
  const [error, setError] = useState('')
  const client = useQueryClient()

  async function submit(event: FormEvent<HTMLFormElement>) {
    event.preventDefault()
    const reason = String(new FormData(event.currentTarget).get('reason') ?? '')
    setError('')
    setPending(true)
    try {
      const result = await writeJson<AdminGame>(`/admin/games/${game.id}/void`, 'PATCH', { reason, version: game.version })
      client.setQueryData(gameQuery(game.id).queryKey, result)
      await Promise.all([
        client.invalidateQueries({ queryKey: gameKeys }),
        client.invalidateQueries({ queryKey: publicHistoryKey }),
      ])
    } catch (failure) {
      setError(failure instanceof HttpError && failure.problem?.detail
        ? failure.problem.detail : 'No se pudo anular la partida.')
      if (failure instanceof HttpError && failure.status === 409) await client.invalidateQueries({ queryKey: gameKeys })
    } finally {
      setPending(false)
    }
  }

  return (
    <Card>
      <h2>Anular partida</h2>
      {confirming
        ? <form className="page-stack" onSubmit={(event) => void submit(event)}>
            <p>La partida se conservará en auditoría y saldrá del historial activo. Esta acción es definitiva.</p>
            <label className="field">Motivo
              <textarea name="reason" required maxLength={500} rows={3} />
            </label>
            {error && <p className="inline-error" role="alert">{error}</p>}
            <div className="row-actions">
              <button type="button" className="button button--secondary" disabled={pending}
                onClick={() => { setConfirming(false); setError('') }}>Cancelar</button>
              <button type="submit" className="button button--danger" disabled={pending}>
                {pending ? 'Anulando…' : 'Confirmar anulación'}
              </button>
            </div>
          </form>
        : <button type="button" className="button button--secondary" onClick={() => setConfirming(true)}>Anular partida</button>}
    </Card>
  )
}
