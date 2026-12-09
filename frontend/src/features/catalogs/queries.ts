import { queryOptions } from '@tanstack/react-query'
import { getJson } from '../../lib/http'

interface CatalogItem {
  id: number
  code: string
  name: string
}

interface Faction extends CatalogItem {
  colorHex: string
  maxCopiesPerGame: number
}

export interface AdminFaction extends Faction {
  active: boolean
}

export interface AdminMap extends CatalogItem {
  active: boolean
}

interface AdminCatalog {
  factions: AdminFaction[]
  maps: AdminMap[]
}

export const adminCatalogQuery = queryOptions({
  queryKey: ['admin', 'catalogs'],
  queryFn: ({ signal }) => getJson<AdminCatalog>('/admin/catalogs', signal),
})
