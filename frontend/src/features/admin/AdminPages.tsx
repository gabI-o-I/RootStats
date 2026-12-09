import { useQuery } from '@tanstack/react-query'
import { useState } from 'react'
import { Link, useSearchParams } from 'react-router'
import { DataTable } from '../../components/DataTable'
import { Pagination } from '../../components/Pagination'
import { Card, ContentState, PageHeader } from '../../components/ui'
import { getJson } from '../../lib/http'
import { readPage, type Page } from '../../lib/pagination'
import { adminCatalogQuery, type AdminFaction, type AdminMap } from '../catalogs/queries'
import type { PlayerOption } from '../games/api'
import { CatalogEditor, type CatalogTarget } from './CatalogEditor'

const pageSize = 20

const actions = [
  { to: '/admin/games/new', title: 'Registrar partida', description: 'Fecha, participantes y resultado.' },
  { to: '/admin/games', title: 'Partidas', description: 'Consulta el historial administrativo.' },
  { to: '/admin/players', title: 'Jugadores', description: 'Gestiona los alias y su estado.' },
  { to: '/admin/catalogs', title: 'Catálogos', description: 'Gestiona las facciones y los mapas.' },
]

export function AdminHome() {
  return (
    <>
      <PageHeader title="Panel de administración" />
      <div className="card-grid">
        {actions.map(({ to, title, description }) => (
          <Card key={to}>
            <h2><Link to={to}>{title}</Link></h2>
            <p className="muted">{description}</p>
          </Card>
        ))}
      </div>
    </>
  )
}

function ActiveStatus({ active }: { active: boolean }) {
  return <span className={active ? 'badge badge--active' : 'badge'}>{active ? 'Activo' : 'Inactivo'}</span>
}

function retryControl(retry: () => void) {
  return <button className="button button--secondary" type="button" onClick={retry}>Reintentar</button>
}

function editControl(name: string, edit: () => void) {
  return <button className="button button--secondary" type="button" aria-label={`Editar ${name}`} onClick={edit}>
    Editar
  </button>
}

export function ManagePlayers() {
  const [params] = useSearchParams()
  const page = readPage(params.get('page'), pageSize)
  const [editing, setEditing] = useState<CatalogTarget>()

  const query = useQuery({
    queryKey: ['admin', 'players', page],
    queryFn: ({ signal }) => getJson<Page<PlayerOption>>(`/admin/players?page=${page}&size=${pageSize}`, signal),
  })

  return (
    <>
      <PageHeader title="Jugadores" description="Catálogo administrativo de alias, incluidos los inactivos." />
      <div className="row-actions">
        <button type="button" className="button button--primary" onClick={() => setEditing({ kind: 'player' })}>
          Nuevo jugador
        </button>
      </div>
      {editing && <CatalogEditor target={editing} key={editing.item?.id ?? 'new'} close={() => setEditing(undefined)} />}
      <Card>
        {query.isPending && <ContentState kind="loading" message="Cargando jugadores…" />}
        {query.isError && <ContentState kind="error" message="No se pudo cargar el catálogo de jugadores."
          action={retryControl(() => void query.refetch())} />}
        {query.isSuccess && (
          <>
            {query.data.items.length === 0
              ? <ContentState kind="empty" message={query.data.totalItems === 0
                  ? 'Todavía no hay jugadores registrados.'
                  : 'No hay jugadores en esta página.'} />
              : <DataTable label="Jugadores registrados" rows={query.data.items} columns={[
                  { title: 'Alias', render: (player) => player.displayName },
                  { title: 'Estado', render: (player) => <ActiveStatus active={player.active} /> },
                  { title: 'Acciones', render: (player) => editControl(player.displayName, () => setEditing({ kind: 'player', item: player })) },
                ]} />}
            <Pagination page={query.data.page} totalPages={query.data.totalPages} />
          </>
        )}
      </Card>
    </>
  )
}

export function ManageCatalogs() {
  const query = useQuery(adminCatalogQuery)
  const [editing, setEditing] = useState<CatalogTarget>()

  return (
    <>
      <PageHeader title="Catálogos" description="Facciones y mapas del grupo, incluidos los inactivos." />
      <div className="row-actions">
        <button type="button" className="button button--primary" onClick={() => setEditing({ kind: 'faction' })}>
          Nueva facción
        </button>
        <button type="button" className="button button--secondary" onClick={() => setEditing({ kind: 'map' })}>
          Nuevo mapa
        </button>
      </div>
      {editing && <CatalogEditor target={editing} key={`${editing.kind}:${editing.item?.id ?? 'new'}`}
        close={() => setEditing(undefined)} />}
      {query.isPending && <Card><ContentState kind="loading" message="Cargando catálogos…" /></Card>}
      {query.isError && <Card><ContentState kind="error" message="No se pudieron cargar los catálogos."
        action={retryControl(() => void query.refetch())} /></Card>}
      {query.isSuccess && (
        <>
          <Card>
            <h2>Facciones</h2>
            {query.data.factions.length === 0
              ? <ContentState kind="empty" message="Todavía no hay facciones." />
              : <DataTable<AdminFaction> label="Facciones del catálogo" rows={query.data.factions} columns={[
                  { title: 'Nombre', render: (faction) => <span className="faction-name">
                    <span className="faction-color" style={{ backgroundColor: faction.colorHex }} aria-hidden="true" />
                    {faction.name}
                  </span> },
                  { title: 'Código', render: (faction) => faction.code },
                  { title: 'Copias por partida', render: (faction) => faction.maxCopiesPerGame },
                  { title: 'Estado', render: (faction) => <ActiveStatus active={faction.active} /> },
                  { title: 'Acciones', render: (faction) => editControl(faction.name, () => setEditing({ kind: 'faction', item: faction })) },
                ]} />}
          </Card>
          <Card>
            <h2>Mapas</h2>
            {query.data.maps.length === 0
              ? <ContentState kind="empty" message="Todavía no hay mapas." />
              : <DataTable<AdminMap> label="Mapas del catálogo" rows={query.data.maps} columns={[
                  { title: 'Nombre', render: (map) => map.name },
                  { title: 'Código', render: (map) => map.code },
                  { title: 'Estado', render: (map) => <ActiveStatus active={map.active} /> },
                  { title: 'Acciones', render: (map) => editControl(map.name, () => setEditing({ kind: 'map', item: map })) },
                ]} />}
          </Card>
        </>
      )}
    </>
  )
}
