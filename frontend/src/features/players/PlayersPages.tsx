import { useQuery } from '@tanstack/react-query'
import { useState, type FormEvent } from 'react'
import { useLocation, useParams, useSearchParams } from 'react-router'
import playersHeading from '../../assets/players-heading.svg'
import { FilterSelect } from '../../components/FilterSelect'
import { NotFoundPage } from '../../components/NotFoundPage'
import { Pagination } from '../../components/Pagination'
import { QueryError } from '../../components/QueryError'
import { Card, ContentState, Metrics, PageHeader, TextField } from '../../components/ui'
import { HttpError } from '../../lib/http'
import { readPage } from '../../lib/pagination'
import { readRouteId } from '../../lib/routeId'
import { historyFiltersQuery } from '../games/publicApi'
import { FactionPerformanceTable, PlayerGrid, PlayerHeader, formatPercent, formatScore } from './PlayerViews'
import { playersQuery, profileFilters, profileQuery } from './api'

const pageSize = 12
const defaultSort = 'wins,desc'

export function PlayersPage() {
  const [params, setParams] = useSearchParams()
  const q = params.get('q') ?? ''
  const sort = params.get('sort') ?? defaultSort
  const page = readPage(params.get('page'), pageSize)
  const players = useQuery(playersQuery(page, pageSize, q, sort))
  const search = params.toString() ? `?${params}` : ''

  function apply(event: FormEvent<HTMLFormElement>) {
    event.preventDefault()
    const values = new FormData(event.currentTarget)
    const next = new URLSearchParams()
    const name = String(values.get('q') ?? '').trim()
    const nextSort = String(values.get('sort') ?? defaultSort)
    if (name) next.set('q', name)
    if (nextSort !== defaultSort) next.set('sort', nextSort)
    setParams(next)
  }

  return (
    <div className="page-stack">
      <PageHeader title={<img className="players-heading" src={playersHeading} alt="Jugadores" width={226.113} height={41.5} />}
        description="Compara el rendimiento y las facciones favoritas de la mesa." />
      <form className="players-search" aria-label="Buscar jugadores" onSubmit={apply} key={search}
        onReset={() => setParams(new URLSearchParams())}>
        <TextField label="Buscar por alias" name="q" placeholder="Buscar por nombre…" maxLength={80} defaultValue={q} />
        <label className="field">Orden
          <select name="sort" defaultValue={sort}>
            <option value={defaultSort}>Victorias</option>
            <option value="games,desc">Partidas</option>
            <option value="winRate,desc">Win rate</option>
            <option value="displayName,asc">Alias</option>
          </select>
        </label>
        <div className="row-actions">
          <button type="submit" className="button button--primary">Buscar</button>
          <button type="reset" className="button button--secondary">Limpiar</button>
        </div>
      </form>
      {players.isPending && <Card><ContentState kind="loading" message="Cargando jugadores…" /></Card>}
      {players.isError && <Card><QueryError error={players.error} message="No se pudo cargar el listado."
        retry={() => void players.refetch()} /></Card>}
      {players.isSuccess && <>
        {players.data.items.length > 0
          ? <>
              <p className="muted players-count" role="status">
                {players.data.totalItems === 1 ? '1 jugador' : `${players.data.totalItems} jugadores`}
              </p>
              <PlayerGrid players={players.data.items} search={search} />
            </>
          : <Card><ContentState kind="empty" message={page > 0 && players.data.totalItems > 0
              ? 'No hay jugadores en esta página.' : q ? 'No hay jugadores con ese alias.' : 'Aún no hay jugadores registrados.'} /></Card>}
        <Pagination page={players.data.page} totalPages={players.data.totalPages} />
      </>}
    </div>
  )
}

export function PlayerProfilePage() {
  const id = readRouteId(useParams().playerId)
  const [params, setParams] = useSearchParams()
  const location = useLocation()
  const savedSearch = (location.state as { playersSearch?: unknown } | null)?.playersSearch
  const back = typeof savedSearch === 'string' && savedSearch.startsWith('?') ? `/players${savedSearch}` : '/players'
  const profile = useQuery({ ...profileQuery(id, params), enabled: id > 0 })
  const player = profile.data
  const filtered = profileFilters.some((name) => Boolean(params.get(name)))

  if (id === 0 || (profile.error instanceof HttpError && profile.error.status === 404)) {
    return <NotFoundPage back={{ to: back, label: 'Volver a jugadores' }} />
  }

  return (
    <div className="page-stack">
      {player
        ? <PlayerHeader player={player} back={back} filtered={filtered} />
        : <PageHeader title="Perfil de jugador" back={{ to: back, label: 'Volver a jugadores' }} />}
      <ProfileFilters key={params.toString()} params={params} apply={(next) => setParams(next, { state: location.state })} />
      {profile.isPending && <Card><ContentState kind="loading" message="Cargando perfil…" /></Card>}
      {profile.isError && <Card><QueryError error={profile.error} message="No se pudo cargar el perfil."
        retry={() => void profile.refetch()} /></Card>}
      {profile.isSuccess && <>
        <Metrics items={[
          { label: 'Partidas jugadas', value: player?.games },
          { label: 'Victorias', value: player?.wins },
          { label: 'Win rate', value: formatPercent(profile.data.winRate) },
          { label: 'Average score', value: formatScore(profile.data.averageScore),
            detail: profile.data.scoredGames === 1 ? '1 partida con puntuación'
              : `${profile.data.scoredGames} partidas con puntuación` },
        ]} />
        <FactionPerformanceTable rows={profile.data.factionStats} filtered={filtered} />
      </>}
    </div>
  )
}

function ProfileFilters({ params, apply }: { params: URLSearchParams; apply: (next: URLSearchParams) => void }) {
  const maps = useQuery(historyFiltersQuery)
  const [dateError, setDateError] = useState(false)

  function submit(event: FormEvent<HTMLFormElement>) {
    event.preventDefault()
    const values = new FormData(event.currentTarget)
    const next = new URLSearchParams()
    for (const name of profileFilters) {
      const value = String(values.get(name) ?? '')
      if (value) next.set(name, value)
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

  return (
    <Card>
      <form className="history-filters" aria-label="Filtrar perfil" onSubmit={submit} onReset={() => {
        setDateError(false)
        apply(new URLSearchParams())
      }}>
        <div className="history-filter-fields">
          <TextField label="Desde" type="date" name="from" defaultValue={params.get('from') ?? ''} />
          <TextField label="Hasta" type="date" name="to" defaultValue={params.get('to') ?? ''}
            aria-invalid={dateError || undefined} aria-describedby={dateError ? 'profile-date-error' : undefined} />
          <FilterSelect label="Mapa" name="mapId" selected={params.get('mapId')} choices={maps.data?.maps ?? []} />
        </div>
        {dateError && <p className="field-error" role="alert" id="profile-date-error">
          La fecha final debe ser igual o posterior a la inicial.
        </p>}
        {maps.isPending && <p className="muted" role="status">Cargando mapas…</p>}
        {maps.isError && <QueryError error={maps.error} message="No se pudieron cargar las opciones de mapa."
          retry={() => void maps.refetch()} />}
        <div className="row-actions">
          <button type="submit" className="button button--primary">Aplicar filtros</button>
          <button type="reset" className="button button--secondary">Limpiar filtros</button>
        </div>
      </form>
    </Card>
  )
}
