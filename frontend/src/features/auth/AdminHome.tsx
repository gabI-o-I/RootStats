import { useState } from 'react'
import { useNavigate } from 'react-router'
import { logout } from '../../lib/auth'

export function AdminHome({ username }: { username: string | null }) {
  const navigate = useNavigate()
  const [pending, setPending] = useState(false)
  const [error, setError] = useState('')

  async function signOut() {
    setError('')
    setPending(true)
    try {
      await logout()
      await navigate('/', { replace: true })
    } catch {
      setError('No se pudo cerrar la sesión. Vuelve a intentarlo.')
    } finally {
      setPending(false)
    }
  }

  return (
    <>
      <h2>Administración</h2>
      <p>Sesión iniciada como <strong>{username}</strong>.</p>
      {error && <p role="alert">{error}</p>}
      <button type="button" disabled={pending} onClick={() => void signOut()}>
        {pending ? 'Cerrando sesión…' : 'Cerrar sesión'}
      </button>
    </>
  )
}
