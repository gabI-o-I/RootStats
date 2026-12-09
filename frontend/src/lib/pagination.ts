export interface Page<T> {
  items: T[]
  page: number
  size: number
  totalItems: number
  totalPages: number
}

export function readPage(value: string | null, pageSize: number): number {
  const page = Number(value ?? 0)
  return Number.isInteger(page) && page >= 0 && page <= Math.floor(2_147_483_647 / pageSize) ? page : 0
}
