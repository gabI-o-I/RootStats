export function readRouteId(value: string | undefined): number {
  if (!value || !/^[1-9][0-9]*$/.test(value)) return 0
  const id = Number(value)
  return Number.isSafeInteger(id) ? id : 0
}
