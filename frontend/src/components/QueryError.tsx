import { HttpError } from '../lib/http'
import { ContentState } from './ui'

export function QueryError({ error, message, retry }: { error: Error; message: string; retry: () => void }) {
  return (
    <ContentState kind="error" message={error instanceof HttpError ? error.problem?.detail ?? message : message}
      action={<button className="button button--secondary" type="button" onClick={retry}>Reintentar</button>} />
  )
}
