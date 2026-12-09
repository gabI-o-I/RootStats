import { useState, type FormEvent } from 'react'
import { Link, Navigate, useNavigate } from 'react-router'
import { login } from '../../lib/auth'
import { HttpError } from '../../lib/http'

export function LoginPage({ isAdmin }: { isAdmin: boolean }) {
  const navigate = useNavigate()
  const [pending, setPending] = useState(false)
  const [error, setError] = useState('')

  if (isAdmin) return <Navigate to="/admin" replace />

  async function submit(event: FormEvent<HTMLFormElement>) {
    event.preventDefault()
    const fields = new FormData(event.currentTarget)
    const username = String(fields.get('username') ?? '')
    const password = String(fields.get('password') ?? '')
    setError('')
    setPending(true)

    try {
      await login(username, password)
      await navigate('/admin', { replace: true })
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
    <>
      <h2>Iniciar sesión</h2>
      <form className="auth-form" onSubmit={(event) => void submit(event)}>
        <label>
          Usuario
          <input name="username" autoComplete="username" maxLength={80} required />
        </label>
        <label>
          Contraseña
          <input name="password" type="password" autoComplete="current-password" maxLength={72} required />
        </label>
        {error && <p role="alert">{error}</p>}
        <button type="submit" disabled={pending}>{pending ? 'Iniciando sesión…' : 'Iniciar sesión'}</button>
      </form>
      <p><Link to="/">Volver al inicio</Link></p>
    </>
  )
}
