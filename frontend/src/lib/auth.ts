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

async function postWithCsrf(path: string, body?: URLSearchParams): Promise<void> {
  const { token, headerName } = await getJson<CsrfToken>('/auth/csrf')
  await request(path, {
    method: 'POST',
    headers: { [headerName]: token },
    body,
  })
}

export function login(username: string, password: string): Promise<void> {
  return postWithCsrf('/auth/login', new URLSearchParams({ username, password }))
}

export function logout(): Promise<void> {
  return postWithCsrf('/auth/logout')
}
