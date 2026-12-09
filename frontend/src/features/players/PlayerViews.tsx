import { Link } from 'react-router'
import { DataTable } from '../../components/DataTable'
import { Card, ContentState } from '../../components/ui'
import type { PlayerFactionStats, PlayerSummary } from './api'

const numbers = new Intl.NumberFormat('es-PE', { maximumFractionDigits: 2 })

export function formatPercent(value: number | null) {
  return value === null ? undefined : `${numbers.format(value)}%`
}

export function formatScore(value: number | null) {
  return value === null ? undefined : `${numbers.format(value)} PV`
}

function Avatar({ name }: { name: string }) {
  const initial = Array.from(name.trim())[0]?.toLocaleUpperCase('es-PE') ?? '•'
  return <span className="player-avatar" aria-hidden="true">{initial}</span>
}

export function PlayerGrid({ players, search }: { players: PlayerSummary[]; search: string }) {
  return (
    <div className="player-grid">
      {players.map((player) => <PlayerCard key={player.id} player={player} search={search} />)}
    </div>
  )
}

function PlayerCard({ player, search }: { player: PlayerSummary; search: string }) {
  return (
    <Card className="player-card">
      <div className="player-identity">
        <Avatar name={player.displayName} />
        <div>
          <h2>{player.displayName}</h2>
          {player.mostPlayedFaction && <p className="muted">{player.mostPlayedFaction.name}</p>}
        </div>
      </div>
      <dl className="player-card-stats">
        <div><dt>Partidas</dt><dd>{player.games}</dd></div>
        <div><dt>Victorias</dt><dd>{player.wins}</dd></div>
        <div><dt>Win rate</dt><dd>{formatPercent(player.winRate) ?? <span aria-label="Sin datos">—</span>}</dd></div>
      </dl>
      <Link to={`/players/${player.id}`} state={search ? { playersSearch: search } : undefined}
        aria-label={`Ver perfil de ${player.displayName}`}>Ver perfil →</Link>
    </Card>
  )
}

export function PlayerHeader({ player, back, filtered }: { player: PlayerSummary; back: string; filtered: boolean }) {
  return (
    <header className="page-heading">
      <Link className="button button--secondary" to={back}>Volver a jugadores</Link>
      <div className="player-identity player-heading">
        <Avatar name={player.displayName} />
        <div>
          <h1>{player.displayName}</h1>
          {player.mostPlayedFaction && <p className="muted">
            {filtered ? 'Facción más jugada en el filtro' : 'Facción más jugada'} · {player.mostPlayedFaction.name}
          </p>}
          {!player.active && <span className="badge">Inactivo</span>}
        </div>
      </div>
    </header>
  )
}

export function FactionPerformanceTable({ rows, filtered }: { rows: PlayerFactionStats[]; filtered: boolean }) {
  return (
    <Card>
      <h2>Rendimiento por facción</h2>
      {rows.length > 0
        ? <>
            <DataTable label="Rendimiento por facción" rows={rows.map((row) => ({ ...row, id: row.faction.id }))}
              columns={[
                { title: 'Facción', render: (row) => <span className="faction-name">
                  <span className="faction-color" style={{ backgroundColor: row.faction.colorHex }} aria-hidden="true" />
                  {row.faction.name}
                </span> },
                { title: 'Partidas', render: (row) => row.games },
                { title: 'Victorias', render: (row) => row.wins },
                { title: 'Use rate', render: (row) => formatPercent(row.useRate) },
                { title: 'Win rate', render: (row) => formatPercent(row.winRate) },
              ]} />
            <p className="metric-note">Use rate mide el porcentaje de partidas con esa facción. Win rate mide el porcentaje ganado al usarla.</p>
          </>
        : <ContentState kind="empty" message={filtered ? 'El jugador no tiene partidas con estos filtros.'
            : 'El jugador todavía no tiene partidas completadas.'} />}
    </Card>
  )
}
