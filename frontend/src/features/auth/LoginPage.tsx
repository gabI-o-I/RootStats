import { useState, type FormEvent } from 'react'
import { Link, Navigate, useNavigate, useSearchParams } from 'react-router'
import { Card, PageHeader, TextField } from '../../components/ui'
import { login } from '../../lib/auth'
import { HttpError } from '../../lib/http'
import { adminDestination } from './adminDestination'

export function LoginPage({ isAdmin }: { isAdmin: boolean }) {
  const navigate = useNavigate()
  const [params] = useSearchParams()
  const destination = adminDestination(params.get('returnTo'))
  const [pending, setPending] = useState(false)
  const [error, setError] = useState('')

  if (isAdmin) return <Navigate to={destination} replace />

  async function submit(event: FormEvent<HTMLFormElement>) {
    event.preventDefault()
    const fields = new FormData(event.currentTarget)
    const username = String(fields.get('username') ?? '')
    const password = String(fields.get('password') ?? '')
    setError('')
    setPending(true)

    try {
      await login(username, password)
      await navigate(destination, { replace: true })
    } catch (failure) {
      if (failure instanceof HttpError && failure.status === 401) {
        setError('Usuario o contraseña incorrectos.')
      } else if (failure instanceof HttpError && failure.status === 429) {
        setError('Demasiados intentos. Vuelve a intentarlo en un minuto.')
      } else {
        setError('No se pudo iniciar sesión. Vuelve a intentarlo.')
      }
    } finally {
      setPending(false)
    }
  }

  return (
    <Card className="login-card">
      <PageHeader title="Iniciar sesión" />
      <form className="auth-form" onSubmit={(event) => void submit(event)}>
        <TextField label="Usuario" name="username" autoComplete="username" maxLength={80} required />
        <TextField label="Contraseña" name="password" type="password" autoComplete="current-password"
          maxLength={72} required />
        {error && <p className="inline-error" role="alert">{error}</p>}
        <button className="button button--primary" type="submit" disabled={pending}>
          {pending ? 'Iniciando sesión…' : 'Iniciar sesión'}
        </button>
      </form>
      <Link to="/">Volver al inicio</Link>
    </Card>
  )
}
