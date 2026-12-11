import { queryOptions } from '@tanstack/react-query'
import { getJson } from '../../lib/http'
import type { FactionRef } from '../games/api'
import { publicHistoryKey, type Overview } from '../games/publicApi'

export interface StatisticsResponse {
  overview: Overview
  factionStats: {
    faction: FactionRef
    games: number
    wins: number
    winRate: number
  }[]
  monthlyActivity: { month: string; games: number }[]
}

export const filterNames = ['from', 'to', 'mapId', 'factionId'] as const

export function statisticsQuery(params: URLSearchParams) {
  const search = params.toString()
  return queryOptions({
    queryKey: [...publicHistoryKey, 'statistics', search],
    queryFn: ({ signal }) => getJson<StatisticsResponse>(`/statistics${search ? `?${search}` : ''}`, signal),
  })
}
