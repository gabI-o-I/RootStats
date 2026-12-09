import { Link, useSearchParams } from 'react-router'

export function Pagination({ page, totalPages }: { page: number; totalPages: number }) {
  const [searchParams] = useSearchParams()
  if (totalPages <= 1 && page === 0) return null

  function pageLink(target: number) {
    const params = new URLSearchParams(searchParams)
    if (target === 0) params.delete('page')
    else params.set('page', String(target))
    const search = params.toString()
    return { search: search ? `?${search}` : '' }
  }

  return (
    <nav className="pagination" aria-label="Paginación">
      {page > 0 && <Link className="button button--secondary" to={pageLink(page - 1)}>Anterior</Link>}
      {page < totalPages
        ? <span>Página {page + 1} de {totalPages}</span>
        : <Link className="button button--secondary" to={pageLink(0)}>Primera página</Link>}
      {page + 1 < totalPages && <Link className="button button--secondary" to={pageLink(page + 1)}>Siguiente</Link>}
    </nav>
  )
}
