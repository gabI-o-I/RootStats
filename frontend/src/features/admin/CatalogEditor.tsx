import { useQueryClient } from '@tanstack/react-query'
import { useId, useState, type FormEvent, type InputHTMLAttributes } from 'react'
import { Card, TextField } from '../../components/ui'
import { writeJson } from '../../lib/auth'
import { HttpError, type ApiProblem } from '../../lib/http'
import type { AdminFaction, AdminMap } from '../catalogs/queries'
import type { PlayerOption } from '../games/api'
import { publicHistoryKey } from '../games/publicApi'
import { playerStatisticsKey } from '../players/api'

export type CatalogTarget =
  | { kind: 'player'; item?: PlayerOption }
  | { kind: 'map'; item?: AdminMap }
  | { kind: 'faction'; item?: AdminFaction }

const targetDetails = {
  player: { name: 'jugador', create: 'Nuevo jugador', path: '/admin/players' },
  map: { name: 'mapa', create: 'Nuevo mapa', path: '/admin/catalogs/maps' },
  faction: { name: 'facción', create: 'Nueva facción', path: '/admin/catalogs/factions' },
}

export function CatalogEditor({ target, close }: { target: CatalogTarget; close: () => void }) {
  const client = useQueryClient()
  const [pending, setPending] = useState(false)
  const [problem, setProblem] = useState<ApiProblem>()
  const [genericError, setGenericError] = useState(false)
  const { item, kind } = target
  const details = targetDetails[kind]
  const nameField = kind === 'player' ? 'displayName' : 'name'

  async function submit(event: FormEvent<HTMLFormElement>) {
    event.preventDefault()
    const fields = new FormData(event.currentTarget)
    const active = fields.has('active')
    if (item?.active && !active && !window.confirm('¿Desactivar este elemento? Se conservará en sus partidas anteriores.')) {
      return
    }
    const payload: Record<string, string | number | boolean> = {
      [nameField]: String(fields.get(nameField) ?? ''),
    }
    if (item) payload.active = active
    if (!item && kind !== 'player') payload.code = String(fields.get('code') ?? '')
    if (kind === 'faction') {
      payload.colorHex = String(fields.get('colorHex') ?? '')
      payload.maxCopiesPerGame = Number(fields.get('maxCopiesPerGame'))
    }

    setPending(true)
    setProblem(undefined)
    setGenericError(false)
    try {
      const path = item ? `${details.path}/${item.id}` : details.path
      await writeJson(path, item ? 'PUT' : 'POST', payload)
      if (kind === 'player') {
        await client.invalidateQueries({ queryKey: ['admin', 'players'] })
      } else {
        await client.invalidateQueries({ queryKey: ['admin', 'catalogs'] })
      }
      await Promise.all([
        client.invalidateQueries({ queryKey: ['admin', 'games'] }),
        client.invalidateQueries({ queryKey: publicHistoryKey }),
        client.invalidateQueries({ queryKey: playerStatisticsKey }),
      ])
      close()
    } catch (failure) {
      if (failure instanceof HttpError && failure.problem) setProblem(failure.problem)
      else setGenericError(true)
    } finally {
      setPending(false)
    }
  }

  const name = item && ('displayName' in item ? item.displayName : item.name)

  return (
    <Card>
      <h2>{item ? `Editar ${details.name}` : details.create}</h2>
      <form className="page-stack" onSubmit={(event) => void submit(event)}>
        <div className="form-fields">
          <CatalogField label={kind === 'player' ? 'Alias' : 'Nombre'} name={nameField} defaultValue={name}
            problem={problem} maxLength={kind === 'player' ? 80 : 100} required autoFocus />
          {kind !== 'player' && !item && <CatalogField label="Código" name="code"
            pattern="[A-Z][A-Z0-9_]*" maxLength={40} required problem={problem} />}
          {target.kind === 'faction' && <>
            <CatalogField label="Color hexadecimal" name="colorHex" placeholder="#254C3A"
              pattern="#[0-9A-Fa-f]{6}" maxLength={7} required
              defaultValue={target.item?.colorHex} problem={problem} />
            <CatalogField label="Copias por partida" name="maxCopiesPerGame" type="number"
              min={1} max={6} required defaultValue={target.item?.maxCopiesPerGame ?? 1} problem={problem} />
          </>}
        </div>
        {item && <label className="check-field"><input type="checkbox" name="active" defaultChecked={item.active} /> Activo</label>}
        {(problem || genericError) && <p className="inline-error" role="alert">
          {problem?.detail ?? 'No se pudo guardar el elemento.'}
        </p>}
        <div className="row-actions">
          <button className="button button--secondary" type="button" onClick={close} disabled={pending}>Cancelar</button>
          <button className="button button--primary" type="submit" disabled={pending}>
            {pending ? 'Guardando…' : 'Guardar cambios'}
          </button>
        </div>
      </form>
    </Card>
  )
}

function CatalogField({ problem, name, ...props }: InputHTMLAttributes<HTMLInputElement> & {
  label: string
  name: string
  problem?: ApiProblem
}) {
  const error = problem?.errors?.find((item) => item.field === name)
  const messageId = useId()
  return <div>
    <TextField name={name} aria-invalid={error ? true : undefined}
      aria-describedby={error ? messageId : undefined} {...props} />
    {error && <p className="field-error" id={messageId}>{error.message}</p>}
  </div>
}
