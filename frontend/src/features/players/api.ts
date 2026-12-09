import { queryOptions } from '@tanstack/react-query'
import { getJson } from '../../lib/http'
import type { Page } from '../../lib/pagination'

interface FactionRef {
  id: number
  name: string
  colorHex: string
}

export interface PlayerSummary {
  id: number
  displayName: string
  active: boolean
  games: number
  wins: number
  winRate: number | null
  mostPlayedFaction: FactionRef | null
}

export interface PlayerFactionStats {
  faction: FactionRef
  games: number
  wins: number
  useRate: number
  winRate: number
}

interface PlayerProfile extends PlayerSummary {
  averageScore: number | null
  scoredGames: number
  factionStats: PlayerFactionStats[]
}

export const playerStatisticsKey = ['players'] as const
export const profileFilters = ['from', 'to', 'mapId'] as const

export function playersQuery(page: number, size: number, search: string, sort: string) {
  const params = new URLSearchParams({ q: search, sort, page: String(page), size: String(size) })
  return queryOptions({
    queryKey: [...playerStatisticsKey, 'list', params.toString()],
    queryFn: ({ signal }) => getJson<Page<PlayerSummary>>(`/players?${params}`, signal),
  })
}

export function profileQuery(id: number, search: URLSearchParams) {
  const filters = new URLSearchParams()
  for (const name of profileFilters) {
    const value = search.get(name)
    if (value) filters.set(name, value)
  }
  const query = filters.toString()
  return queryOptions({
    queryKey: [...playerStatisticsKey, id, query],
    queryFn: ({ signal }) => getJson<PlayerProfile>(`/players/${id}${query ? `?${query}` : ''}`, signal),
  })
}
