export class HttpError extends Error {
  readonly status: number

  constructor(status: number) {
    super(`HTTP ${status}`)
    this.name = 'HttpError'
    this.status = status
  }
}

export async function request(path: string, options: RequestInit = {}): Promise<Response> {
  const base = import.meta.env.VITE_API_BASE_URL ?? '/api/v1'
  const headers = new Headers(options.headers)
  headers.set('Accept', 'application/json, application/problem+json')
  const response = await fetch(`${base}${path}`, {
    ...options,
    headers,
    credentials: 'same-origin',
  })

  if (!response.ok) {
    throw new HttpError(response.status)
  }

  return response
}

export async function getJson<T = unknown>(path: string, signal?: AbortSignal): Promise<T> {
  const response = await request(path, { signal })
  return response.json() as Promise<T>
}
