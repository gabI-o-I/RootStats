import { queryOptions } from '@tanstack/react-query'
import { getJson } from '../../lib/http'
import type { Page } from '../../lib/pagination'
import type { GameDetail, GameSummary } from './api'

export interface Overview {
  games: number
  uniquePlayers: number
  usedFactions: number
  totalMinutes: number
  timedGames: number
  averageDuration: number | null
  averageWinningScore: number | null
  scoredWinners: number
  averagePlayers: number | null
}

interface HomeResponse {
  overview: Overview
  latestGames: GameSummary[]
}

interface FilterOptions {
  maps: { id: number; name: string }[]
  players: { id: number; displayName: string }[]
  factions: { id: number; name: string; colorHex: string }[]
}

export const publicHistoryKey = ['history'] as const

export const homeQuery = queryOptions({
  queryKey: [...publicHistoryKey, 'home'],
  queryFn: ({ signal }) => getJson<HomeResponse>('/home', signal),
})

export const historyFiltersQuery = queryOptions({
  queryKey: [...publicHistoryKey, 'filters'],
  queryFn: ({ signal }) => getJson<FilterOptions>('/games/filters', signal),
})

export const historyFilterNames = ['from', 'to', 'mapId', 'playerId', 'factionId', 'sort'] as const

export function publicGamesQuery(page: number, size: number, searchParams: URLSearchParams) {
  const search = new URLSearchParams({ page: String(page), size: String(size) })
  for (const name of historyFilterNames) {
    const value = searchParams.get(name)
    if (value) search.set(name, value)
  }
  return queryOptions({
    queryKey: [...publicHistoryKey, 'games', search.toString()],
    queryFn: ({ signal }) => getJson<Page<GameSummary>>(`/games?${search}`, signal),
  })
}

export function publicGameQuery(id: number) {
  return queryOptions({
    queryKey: [...publicHistoryKey, 'game', id],
    queryFn: ({ signal }) => getJson<GameDetail>(`/games/${id}`, signal),
  })
}
