import { useId, type InputHTMLAttributes, type ReactNode } from 'react'
import { Link } from 'react-router'

export function PageHeader({ title, description, back }: {
  title: ReactNode
  description?: string
  back?: { to: string; label: string }
}) {
  return (
    <header className="page-heading">
      {back && <Link to={back.to} className="button button--secondary">{back.label}</Link>}
      <h1>{title}</h1>
      {description && <p className="muted">{description}</p>}
    </header>
  )
}

export function Card({ children, className = '' }: { children: ReactNode; className?: string }) {
  return <div className={`card ${className}`}>{children}</div>
}

export function Metrics({ items }: { items: readonly { label: string; value?: ReactNode; detail?: string }[] }) {
  return (
    <dl className="metrics">
      {items.map(({ label, value, detail }) => (
        <div className="card metric" key={label}>
          <dt>{label}</dt>
          <dd>
            {value ?? <span aria-label="Sin datos">—</span>}
            {detail && <small className="metric-note">{detail}</small>}
          </dd>
        </div>
      ))}
    </dl>
  )
}

export function TextField({ label, id, ...props }: InputHTMLAttributes<HTMLInputElement> & { label: string }) {
  const fieldId = useId()
  const inputId = id ?? fieldId
  return (
    <div className="field">
      <label htmlFor={inputId}>{label}</label>
      <input id={inputId} {...props} />
    </div>
  )
}

export function ContentState({ kind, message, action }: {
  kind: 'empty' | 'loading' | 'error'
  message: string
  action?: ReactNode
}) {
  if (kind === 'loading') {
    return (
      <div className="content-state" role="status">
        <p>{message}</p>
        <div className="skeleton" aria-hidden="true"><span /><span /><span /></div>
      </div>
    )
  }

  return (
    <div className={`content-state content-state--${kind}`}>
      <p role={kind === 'error' ? 'alert' : undefined}>{message}</p>
      {action}
    </div>
  )
}
