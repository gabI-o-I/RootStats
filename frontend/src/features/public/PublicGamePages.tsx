import { useQuery } from '@tanstack/react-query'
import { useState, type FormEvent } from 'react'
import { Link, useLocation, useParams, useSearchParams } from 'react-router'
import { DataTable } from '../../components/DataTable'
import { Pagination } from '../../components/Pagination'
import { Card, ContentState, PageHeader, TextField } from '../../components/ui'
import { HttpError } from '../../lib/http'
import { readPage } from '../../lib/pagination'
import { gameDate, scoreLabels, setupLabels, victoryLabels, type GameSummary } from '../games/api'
import { historyFilterNames, historyFiltersQuery, publicGameQuery, publicGamesQuery } from '../games/publicApi'
import { NotFoundPage } from './PublicPages'

const pageSize = 20
const descending = 'playedOn,desc'

export function GameReadError({ error, message, retry }: { error: Error; message: string; retry: () => void }) {
  return (
    <ContentState kind="error" message={error instanceof HttpError ? error.problem?.detail ?? message : message}
      action={<button className="button button--secondary" type="button" onClick={retry}>Reintentar</button>} />
  )
}

export function Winners({ winners }: { winners: GameSummary['winners'] }) {
  if (winners.length === 0) return '—'
  return (
    <ul className="result-list">
      {winners.map(({ player, faction, victoryMethod }) => <li key={player.id}>
        <strong>{faction.name}</strong> <span>{player.displayName} · {victoryLabels[victoryMethod]}</span>
      </li>)}
    </ul>
  )
}

export function GamesTable({ rows, label, historySearch }: {
  rows: GameSummary[]
  label: string
  historySearch?: string
}) {
  return (
    <DataTable label={label} rows={rows} columns={[
      { title: 'Fecha', render: (game) => gameDate(game.playedOn) },
      { title: 'Mapa', render: (game) => <Link to={`/games/${game.id}`} state={historySearch ? { historySearch } : undefined}
          aria-label={`Ver partida en ${game.map.name} del ${gameDate(game.playedOn)}`}>{game.map.name}</Link> },
      { title: 'Participantes', render: (game) => game.participantCount },
      { title: 'Ganadores', render: (game) => <Winners winners={game.winners} /> },
      { title: 'Puntos', render: (game) => game.winners.map((winner) =>
          winner.finalScore === null ? '—' : `${winner.finalScore} PV`).join(' · ') || '—' },
      { title: 'Duración', render: (game) => game.durationMinutes === null ? '—' : `${game.durationMinutes} min` },
    ]} />
  )
}

export function GamesPage() {
  const [params, setParams] = useSearchParams()
  const page = readPage(params.get('page'), pageSize)
  const games = useQuery(publicGamesQuery(page, pageSize, params))
  const filtered = historyFilterNames.some((name) => name !== 'sort' && Boolean(params.get(name)))

  return (
    <div className="page-stack">
      <PageHeader title="Historial" description="Consulta las partidas registradas y sus resultados." />
      <HistoryFilters key={params.toString()} params={params} apply={setParams} />
      <Card>
        {games.isPending && <ContentState kind="loading" message="Cargando partidas…" />}
        {games.isError && <GameReadError error={games.error} message="No se pudo cargar el historial."
          retry={() => void games.refetch()} />}
        {games.isSuccess && <>
          {games.data.items.length > 0
            ? <GamesTable rows={games.data.items} label="Partidas del historial" historySearch={`?${params}`} />
            : <ContentState kind="empty" message={filtered
                ? 'No hay partidas que coincidan con los filtros.'
                : page > 0 ? 'No hay partidas en esta página.' : 'Aún no se han registrado partidas.'} />}
          <Pagination page={games.data.page} totalPages={games.data.totalPages} />
        </>}
      </Card>
    </div>
  )
}

function HistoryFilters({ params, apply }: { params: URLSearchParams; apply: (params: URLSearchParams) => void }) {
  const options = useQuery(historyFiltersQuery)
  const [dateError, setDateError] = useState(false)

  function submit(event: FormEvent<HTMLFormElement>) {
    event.preventDefault()
    const data = new FormData(event.currentTarget)
    const next = new URLSearchParams()
    for (const name of historyFilterNames) {
      const value = String(data.get(name) ?? '')
      if (value && (name !== 'sort' || value !== descending)) next.set(name, value)
    }
    const from = next.get('from')
    const to = next.get('to')
    if (from && to && from > to) {
      setDateError(true)
      return
    }
    setDateError(false)
    apply(next)
  }

  function reset() {
    setDateError(false)
    apply(new URLSearchParams())
  }

  return (
    <Card>
      <form className="history-filters" aria-label="Filtrar partidas" onSubmit={submit} onReset={reset}>
        <div className="history-filter-fields">
          <TextField label="Desde" type="date" name="from" defaultValue={params.get('from') ?? ''} />
          <TextField label="Hasta" type="date" name="to" defaultValue={params.get('to') ?? ''}
            aria-invalid={dateError || undefined} aria-describedby={dateError ? 'history-date-error' : undefined} />
          <FilterSelect label="Mapa" name="mapId" selected={params.get('mapId')}
            choices={options.data?.maps.map((map) => ({ id: map.id, name: map.name })) ?? []} />
          <FilterSelect label="Jugador" name="playerId" selected={params.get('playerId')}
            choices={options.data?.players.map((player) => ({ id: player.id, name: player.displayName })) ?? []} />
          <FilterSelect label="Facción" name="factionId" selected={params.get('factionId')}
            choices={options.data?.factions.map((faction) => ({ id: faction.id, name: faction.name })) ?? []} />
          <label className="field">Orden
            <select name="sort" defaultValue={params.get('sort') ?? descending}>
              <option value={descending}>Más recientes</option><option value="playedOn,asc">Más antiguas</option>
            </select>
          </label>
        </div>
        {dateError && <p className="field-error" role="alert" id="history-date-error">
          La fecha final debe ser igual o posterior a la inicial.
        </p>}
        {options.isPending && <p className="muted" role="status">Cargando opciones de filtros…</p>}
        {options.isError && <GameReadError error={options.error} message="No se pudieron cargar las opciones de filtros."
          retry={() => void options.refetch()} />}
        <div className="row-actions">
          <button className="button button--primary" type="submit">Aplicar filtros</button>
          <button className="button button--secondary" type="reset">Limpiar filtros</button>
        </div>
      </form>
    </Card>
  )
}

function FilterSelect({ label, name, selected, choices }: {
  label: string
  name: string
  selected: string | null
  choices: { id: number; name: string }[]
}) {
  const hasChoice = choices.some(({ id }) => String(id) === selected)
  return (
    <label className="field">{label}
      <select name={name} defaultValue={selected ?? ''}>
        <option value="">Cualquiera</option>
        {selected && !hasChoice && <option value={selected}>Selección {selected}</option>}
        {choices.map(({ id, name: text }) => <option key={id} value={id}>{text}</option>)}
      </select>
    </label>
  )
}

export function GameDetailPage() {
  const raw = useParams().gameId
  const id = raw && /^[1-9][0-9]*$/.test(raw) && Number.isSafeInteger(Number(raw)) ? Number(raw) : 0
  const game = useQuery({ ...publicGameQuery(id), enabled: id > 0 })
  const location = useLocation()
  const historySearch = (location.state as { historySearch?: unknown } | null)?.historySearch
  const back = {
    to: typeof historySearch === 'string' && historySearch.startsWith('?') ? `/games${historySearch}` : '/games',
    label: 'Volver al historial',
  }

  if (id === 0 || (game.error instanceof HttpError && game.error.status === 404)) return <NotFoundPage back={back} />
  if (game.isPending) return <Card><ContentState kind="loading" message="Cargando partida…" /></Card>
  if (game.isError) return <Card><GameReadError error={game.error} message="No se pudo cargar la partida."
    retry={() => void game.refetch()} /></Card>

  const record = game.data
  const playerNames = new Map(record.participants.map((row) => [row.player.id, row.player.displayName]))
  const winners = record.participants.flatMap((row) =>
    row.victoryMethod ? [{ ...row, victoryMethod: row.victoryMethod }] : [])

  return (
    <div className="page-stack">
      <PageHeader title={`Partida en ${record.map.name}`} description={gameDate(record.playedOn)} back={back} />
      <Card>
        <h2>Resultado</h2>
        <dl className="record-facts">
          <div><dt>Preparación</dt><dd>{setupLabels[record.setupType]}</dd></div>
          <div><dt>Duración</dt><dd>{record.durationMinutes === null ? 'Desconocida' : `${record.durationMinutes} min`}</dd></div>
          <div><dt>Ganadores</dt><dd><Winners winners={winners} /></dd></div>
        </dl>
      </Card>
      <Card>
        <h2>Participantes</h2>
        <DataTable label="Resultados de los participantes"
          rows={record.participants.map((row) => ({ ...row, id: row.player.id }))}
          columns={[
            { title: 'Jugador', render: (row) => row.player.displayName },
            { title: 'Facción', render: (row) => row.faction.name },
            { title: 'Asiento', render: (row) => row.seatOrder ?? '—' },
            { title: 'Puntuación', render: (row) => row.finalScore === null
                ? scoreLabels[row.scoreStatus] : `${row.finalScore} PV` },
            { title: 'Victoria', render: (row) => row.victoryMethod ? victoryLabels[row.victoryMethod] : '—' },
            { title: 'Aliado', render: (row) => row.coalitionPartnerPlayerId === null
                ? '—' : playerNames.get(row.coalitionPartnerPlayerId) ?? '—' },
          ]} />
      </Card>
    </div>
  )
}
