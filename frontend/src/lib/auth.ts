import { getJson, request } from './http'

export interface Session {
  authenticated: boolean
  username: string | null
  role: string | null
}

interface CsrfToken {
  token: string
  headerName: string
}

export function getSession(signal: AbortSignal): Promise<Session> {
  return getJson<Session>('/auth/me', signal)
}

export async function requestWithCsrf(path: string, options: RequestInit): Promise<Response> {
  const { token, headerName } = await getJson<CsrfToken>('/auth/csrf')
  const headers = new Headers(options.headers)
  headers.set(headerName, token)
  return request(path, { ...options, headers })
}

export async function login(username: string, password: string): Promise<void> {
  await requestWithCsrf('/auth/login', { method: 'POST', body: new URLSearchParams({ username, password }) })
}

export async function logout(): Promise<void> {
  await requestWithCsrf('/auth/logout', { method: 'POST' })
}

export async function writeJson<T>(path: string, method: 'POST' | 'PUT' | 'PATCH', input: unknown): Promise<T> {
  const response = await requestWithCsrf(path, {
    method,
    headers: { 'Content-Type': 'application/json' },
    body: JSON.stringify(input),
  })
  return response.json() as Promise<T>
}
