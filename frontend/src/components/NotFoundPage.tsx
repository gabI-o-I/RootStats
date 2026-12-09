import { Link } from 'react-router'
import { Card, PageHeader } from './ui'

export function NotFoundPage({ back = { to: '/', label: 'Volver al inicio' } }: {
  back?: { to: string; label: string }
}) {
  return (
    <Card>
      <PageHeader title="Página no encontrada" />
      <p className="muted">Comprueba la dirección o vuelve a una sección del sitio.</p>
      <Link className="button button--primary" to={back.to}>{back.label}</Link>
    </Card>
  )
}
