import { queryOptions } from '@tanstack/react-query'
import { getJson } from '../../lib/http'
import type { Page } from '../../lib/pagination'

export type GameStatus = 'COMPLETED' | 'VOIDED'
export type SetupType = 'STANDARD' | 'ADVANCED' | 'CUSTOM'
export type ScoreStatus = 'TRACKED' | 'NOT_TRACKED' | 'UNKNOWN'
export type VictoryMethod = 'POINTS' | 'DOMINANCE' | 'COALITION'

interface MapRef { id: number; name: string }
interface PlayerRef { id: number; displayName: string }
export interface FactionRef { id: number; name: string; colorHex: string }

export interface PlayerOption extends PlayerRef {
  active: boolean
}

interface Winner {
  player: PlayerRef
  faction: FactionRef
  victoryMethod: VictoryMethod
  finalScore: number | null
}

interface GameParticipant {
  player: PlayerRef
  faction: FactionRef
  seatOrder: number | null
  scoreStatus: ScoreStatus
  finalScore: number | null
  victoryMethod: VictoryMethod | null
  coalitionPartnerPlayerId: number | null
}

export interface GameSummary {
  id: number
  playedOn: string
  map: MapRef
  durationMinutes: number | null
  participantCount: number
  winners: Winner[]
}

interface AdminGameSummary extends GameSummary {
  status: GameStatus
}

export interface GameWarning { code: string; message: string }

export interface GameDetail {
  id: number
  playedOn: string
  map: MapRef
  setupType: SetupType
  durationMinutes: number | null
  participants: GameParticipant[]
}

export interface AdminGame extends GameDetail {
  notes: string | null
  status: GameStatus
  version: number
  updatedAt: string
  updatedBy: string
  voidedAt: string | null
  voidedBy: string | null
  voidReason: string | null
  warnings: GameWarning[]
}

interface AuditEvent {
  id: number
  actor: string
  eventType: 'CREATED' | 'UPDATED' | 'VOIDED'
  occurredAt: string
  reason: string | null
}

export const gameKeys = ['admin', 'games'] as const

export function gamesQuery(page: number, size: number, includeVoided: boolean) {
  return queryOptions({
    queryKey: [...gameKeys, { page, size, includeVoided }],
    queryFn: ({ signal }) =>
      getJson<Page<AdminGameSummary>>(`/admin/games?page=${page}&size=${size}&includeVoided=${includeVoided}`, signal),
  })
}

export function gameQuery(id: number) {
  return queryOptions({
    queryKey: [...gameKeys, id],
    queryFn: ({ signal }) => getJson<AdminGame>(`/admin/games/${id}`, signal),
  })
}

export function gameAuditQuery(id: number) {
  return queryOptions({
    queryKey: [...gameKeys, id, 'audit'],
    queryFn: ({ signal }) => getJson<AuditEvent[]>(`/admin/games/${id}/audit`, signal),
  })
}

export const playerOptionsQuery = queryOptions({
  queryKey: ['admin', 'players', 'options'],
  queryFn: async ({ signal }) => {
    const first = await getJson<Page<PlayerOption>>('/admin/players?size=100', signal)
    const options = [...first.items]
    for (let page = 1; page < first.totalPages; page++) {
      const result = await getJson<Page<PlayerOption>>(`/admin/players?size=100&page=${page}`, signal)
      options.push(...result.items)
    }
    return options
  },
})

export const setupLabels: Record<SetupType, string> = {
  STANDARD: 'Estándar', ADVANCED: 'Avanzada', CUSTOM: 'Personalizada',
}

export const victoryLabels: Record<VictoryMethod, string> = {
  POINTS: 'Puntos', DOMINANCE: 'Dominación', COALITION: 'Coalición',
}

export const scoreLabels: Record<ScoreStatus, string> = {
  TRACKED: 'Contabilizada', NOT_TRACKED: 'No contabilizada', UNKNOWN: 'Desconocida',
}

export function gameDate(value: string) {
  return new Intl.DateTimeFormat('es-PE', { dateStyle: 'medium', timeZone: 'UTC' })
    .format(new Date(`${value}T00:00:00Z`))
}
