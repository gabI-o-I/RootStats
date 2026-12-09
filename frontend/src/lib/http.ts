export interface ApiProblem {
  code?: string
  detail?: string
  errors?: { field: string; code: string; message: string }[]
}

export class HttpError extends Error {
  readonly status: number
  readonly problem: ApiProblem | undefined

  constructor(status: number, problem?: ApiProblem) {
    super(problem?.detail ?? `HTTP ${status}`)
    this.name = 'HttpError'
    this.status = status
    this.problem = problem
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
    const contentType = response.headers.get('Content-Type')
    const problem = contentType?.includes('application/problem+json')
      ? await response.json().catch(() => undefined) as ApiProblem | undefined
      : undefined
    throw new HttpError(response.status, problem)
  }

  return response
}

export async function getJson<T = unknown>(path: string, signal?: AbortSignal): Promise<T> {
  const response = await request(path, { signal })
  return response.json() as Promise<T>
}
