import { useQuery } from '@tanstack/react-query'
import { useState, type FormEvent } from 'react'
import { Link, useSearchParams } from 'react-router'
import { DataTable } from '../../components/DataTable'
import { FilterSelect } from '../../components/FilterSelect'
import { QueryError } from '../../components/QueryError'
import { Card, ContentState, Metrics, PageHeader, TextField } from '../../components/ui'
import { historyFiltersQuery, publicGamesQuery } from '../games/publicApi'
import { GamesTable } from '../public/PublicGamePages'
import { filterNames, statisticsQuery, type StatisticsResponse } from './api'

const number = new Intl.NumberFormat('es-PE', { maximumFractionDigits: 2 })
const monthDisplay = new Intl.DateTimeFormat('es-PE', { month: 'short', year: 'numeric', timeZone: 'UTC' })

function formatMonth(month: string) {
  const date = new Date(`${month}-01T00:00:00Z`)
  return Number.isNaN(date.getTime()) ? month : monthDisplay.format(date)
}

function formatMetric(value: number | null, suffix = '') {
  return value === null ? undefined : number.format(value) + suffix
}

export function StatisticsPage() {
  const [params, setParams] = useSearchParams()
  const filters = new URLSearchParams()
  for (const key of filterNames) {
    const value = params.get(key)
    if (value) filters.set(key, value)
  }
  const analytics = useQuery(statisticsQuery(filters))
  const games = useQuery({ ...publicGamesQuery(0, 5, filters), enabled: analytics.isSuccess })
  const search = filters.toString()
  const historyUrl = search ? `/games?${search}` : '/games'

  return (
    <div className="page-stack">
      <PageHeader title="Estadísticas" description="Analiza el historial y el rendimiento de las facciones." />
      <StatisticsFilters key={search} params={filters} apply={setParams} />
      {analytics.isPending && <Card><ContentState kind="loading" message="Cargando estadísticas…" /></Card>}
      {analytics.isError && <Card><QueryError error={analytics.error} message="No se pudieron cargar las estadísticas."
        retry={() => void analytics.refetch()} /></Card>}
      {analytics.isSuccess && <>
        <OverviewCards overview={analytics.data.overview} />
        <StatisticsCharts factions={analytics.data.factionStats} months={analytics.data.monthlyActivity} />
        <Card>
          <div className="section-heading">
            <h2>Últimas partidas</h2>
            <Link to={historyUrl}>Ver historial →</Link>
          </div>
          {games.isPending && <ContentState kind="loading" message="Cargando partidas…" />}
          {games.isError && <QueryError error={games.error} message="No se pudieron cargar las partidas."
            retry={() => void games.refetch()} />}
          {games.isSuccess && (games.data.items.length
            ? <GamesTable rows={games.data.items} label="Últimas partidas según los filtros"
                historySearch={search ? `?${search}` : undefined} />
            : <ContentState kind="empty" message="No hay partidas completadas para estos filtros." />)}
        </Card>
      </>}
    </div>
  )
}

function OverviewCards({ overview }: { overview: StatisticsResponse['overview'] }) {
  return <Metrics items={[
    { label: 'Total de partidas', value: number.format(overview.games) },
    { label: 'Duración media', value: formatMetric(overview.averageDuration, ' min'),
      detail: `${number.format(overview.timedGames)} con duración` },
    { label: 'Puntuación ganadora', value: formatMetric(overview.averageWinningScore, ' PV'),
      detail: `${number.format(overview.scoredWinners)} con puntuación` },
    { label: 'Jugadores por partida', value: formatMetric(overview.averagePlayers) },
  ]} />
}

function StatisticsFilters({ params, apply }: {
  params: URLSearchParams
  apply: (params: URLSearchParams) => void
}) {
  const options = useQuery(historyFiltersQuery)
  const [dateError, setDateError] = useState(false)

  function submit(event: FormEvent<HTMLFormElement>) {
    event.preventDefault()
    const values = new FormData(event.currentTarget)
    const next = new URLSearchParams()
    for (const field of filterNames) {
      const value = String(values.get(field) ?? '')
      if (value) next.set(field, value)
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
      <form className="history-filters" aria-label="Filtrar estadísticas" onSubmit={submit} onReset={() => {
        setDateError(false)
        apply(new URLSearchParams())
      }}>
        <div className="history-filter-fields statistics-filter-fields">
          <TextField label="Desde" type="date" name="from" defaultValue={params.get('from') ?? ''} />
          <TextField label="Hasta" type="date" name="to" defaultValue={params.get('to') ?? ''}
            aria-invalid={dateError || undefined} aria-describedby={dateError ? 'statistics-date-error' : undefined} />
          <FilterSelect label="Mapa" name="mapId" selected={params.get('mapId')} choices={options.data?.maps ?? []} />
          <FilterSelect label="Facción" name="factionId" selected={params.get('factionId')}
            choices={options.data?.factions ?? []} />
        </div>
        {dateError && <p className="field-error" role="alert" id="statistics-date-error">
          La fecha final debe ser igual o posterior a la inicial.
        </p>}
        {options.isPending && <p className="muted" role="status">Cargando mapas y facciones…</p>}
        {options.isError && <QueryError error={options.error} message="No se pudieron cargar las opciones."
          retry={() => void options.refetch()} />}
        <div className="row-actions">
          <button type="submit" className="button button--primary">Aplicar filtros</button>
          <button type="reset" className="button button--secondary">Limpiar filtros</button>
        </div>
      </form>
    </Card>
  )
}

function StatisticsCharts({ factions, months }: {
  factions: StatisticsResponse['factionStats']
  months: StatisticsResponse['monthlyActivity']
}) {
  const highest = Math.max(1, ...months.map((month) => month.games))

  return (
    <div className="statistics-charts">
      <Card>
        <h2>Victorias por facción</h2>
        <p className="metric-note">Porcentaje de participaciones ganadas al jugar cada facción.</p>
        {factions.length ? <>
          <ul className="faction-chart">
            {factions.map((row) => <li key={row.faction.id}>
              <div><span>{row.faction.name}</span><strong>{number.format(row.winRate)}%</strong></div>
              <div className="chart-track" aria-hidden="true">
                <span style={{ width: `${row.winRate}%`, backgroundColor: row.faction.colorHex }} />
              </div>
            </li>)}
          </ul>
          <details className="chart-table">
            <summary>Ver tabla de facciones</summary>
            <DataTable label="Victorias por facción" rows={factions.map((row) => ({ ...row, id: row.faction.id }))}
              columns={[
                { title: 'Facción', render: (row) => row.faction.name },
                { title: 'Participaciones', render: (row) => row.games },
                { title: 'Victorias', render: (row) => row.wins },
                { title: 'Tasa', render: (row) => `${number.format(row.winRate)}%` },
              ]} />
          </details>
        </> : <ContentState kind="empty" message="No hay participaciones para estos filtros." />}
      </Card>
      <Card>
        <h2>Actividad mensual</h2>
        <p className="metric-note">Partidas completadas por mes.</p>
        {months.length ? <>
          <div className="monthly-scroll" tabIndex={0} role="region" aria-label="Gráfico mensual desplazable. Datos en la tabla siguiente.">
            <ol className="monthly-chart" aria-hidden="true">
              {months.map((row) => <li key={row.month} title={`${formatMonth(row.month)} · ${row.games} partidas`}>
                <div className="monthly-column">
                  <div className={row.games === highest ? 'monthly-bar monthly-peak' : 'monthly-bar'}
                    style={{ height: `${row.games / highest * 100}%` }}>
                    <strong>{row.games}</strong>
                  </div>
                </div>
                <span className="month-label">{formatMonth(row.month)}</span>
              </li>)}
            </ol>
          </div>
          <details className="chart-table">
            <summary>Ver tabla de actividad</summary>
            <DataTable label="Actividad mensual" rows={months.map((row, index) => ({ ...row, id: index }))}
              columns={[
                { title: 'Mes', render: (row) => formatMonth(row.month) },
                { title: 'Partidas', render: (row) => row.games },
              ]} />
          </details>
        </> : <ContentState kind="empty" message="No hay actividad mensual para estos filtros." />}
      </Card>
    </div>
  )
}
