import { useQuery, useQueryClient } from '@tanstack/react-query'
import { useEffect, useRef, useState, type ReactNode } from 'react'
import { useFieldArray, useForm, useWatch, type FieldPath, type UseFormReturn } from 'react-hook-form'
import { Link, useBeforeUnload, useBlocker, useNavigate, useOutletContext, useParams } from 'react-router'
import { Card, ContentState, PageHeader } from '../../components/ui'
import type { BeforeSignOut } from '../../layouts/AdminLayout'
import { writeJson } from '../../lib/auth'
import { HttpError } from '../../lib/http'
import { adminCatalogQuery, type AdminFaction, type AdminMap } from '../catalogs/queries'
import { NotFoundPage } from '../../components/NotFoundPage'
import { GameLoadError } from './AdminGamePages'
import { readRouteId } from '../../lib/routeId'
import {
  gameKeys, gameQuery, playerOptionsQuery, scoreLabels, setupLabels, victoryLabels,
  type AdminGame, type PlayerOption, type ScoreStatus, type SetupType, type VictoryMethod,
} from './api'
import { publicHistoryKey } from './publicApi'
import { playerStatisticsKey } from '../players/api'

interface ParticipantDraft {
  playerId: string
  factionId: string
  seatOrder: string
  scoreStatus: ScoreStatus
  finalScore: string
  victoryMethod: VictoryMethod | ''
  coalitionPartnerPlayerId: string
}

interface Values {
  playedOn: string
  mapId: string
  setupType: SetupType
  durationMinutes: string
  notes: string
  participants: ParticipantDraft[]
  simultaneousPointsConfirmed: boolean
}

const back = { to: '/admin/games', label: 'Volver a partidas' }

function blankParticipant(): ParticipantDraft {
  return {
    playerId: '', factionId: '', seatOrder: '', scoreStatus: 'TRACKED',
    finalScore: '', victoryMethod: '', coalitionPartnerPlayerId: '',
  }
}

function initialValues(game: AdminGame | undefined): Values {
  if (!game) {
    return { playedOn: '', mapId: '', setupType: 'STANDARD', durationMinutes: '', notes: '',
      participants: [blankParticipant(), blankParticipant()], simultaneousPointsConfirmed: false }
  }
  return {
    playedOn: game.playedOn, mapId: String(game.map.id), setupType: game.setupType,
    durationMinutes: String(game.durationMinutes ?? ''), notes: game.notes ?? '',
    participants: game.participants.map((row) => ({
      playerId: String(row.player.id), factionId: String(row.faction.id), seatOrder: String(row.seatOrder ?? ''),
      scoreStatus: row.scoreStatus, finalScore: String(row.finalScore ?? ''), victoryMethod: row.victoryMethod ?? '',
      coalitionPartnerPlayerId: String(row.coalitionPartnerPlayerId ?? ''),
    })),
    simultaneousPointsConfirmed: game.participants.filter((row) => row.victoryMethod === 'POINTS').length > 1,
  }
}

function integerOrNull(value: string) {
  return value === '' ? null : Number(value)
}

function toInput(values: Values, version?: number) {
  return {
    ...values,
    version,
    mapId: Number(values.mapId),
    durationMinutes: integerOrNull(values.durationMinutes),
    notes: values.notes.trim() || null,
    participants: values.participants.map((row) => ({
      ...row,
      playerId: Number(row.playerId),
      factionId: Number(row.factionId),
      seatOrder: integerOrNull(row.seatOrder),
      finalScore: row.scoreStatus === 'TRACKED' ? integerOrNull(row.finalScore) : null,
      victoryMethod: row.victoryMethod || null,
      coalitionPartnerPlayerId: integerOrNull(row.coalitionPartnerPlayerId),
    })),
  }
}

export function GameFormPage({ editing = false }: { editing?: boolean }) {
  const id = readRouteId(useParams().gameId)
  const game = useQuery({ ...gameQuery(id), enabled: editing && id > 0, refetchOnWindowFocus: false })
  const catalog = useQuery(adminCatalogQuery)
  const players = useQuery(playerOptionsQuery)
  const [revision, setRevision] = useState(0)

  if (editing && (id === 0 || (game.error instanceof HttpError && game.error.status === 404))) {
    return <NotFoundPage back={back} />
  }
  if (!catalog.data || !players.data || (editing && !game.data)) {
    if (catalog.isError || players.isError || (editing && game.isError)) {
      return <GameLoadError retry={() => {
        void catalog.refetch()
        void players.refetch()
        if (editing) void game.refetch()
      }} />
    }
    return <Card><ContentState kind="loading" message="Cargando formulario…" /></Card>
  }
  const current = editing ? game.data : undefined
  if (current?.status === 'VOIDED') {
    return <Card><ContentState kind="empty" message="La partida está anulada."
      action={<Link to={`/admin/games/${current.id}`}>Ver partida</Link>} /></Card>
  }
  if (!editing && (players.data.filter((player) => player.active).length < 2
      || !catalog.data.maps.some((map) => map.active) || !catalog.data.factions.some((faction) => faction.active))) {
    return <>
      <PageHeader title="Registrar partida" back={back} />
      <Card><ContentState kind="empty" message="Para registrar una partida necesitas dos jugadores activos, un mapa y facciones disponibles."
        action={<div className="row-actions"><Link to="/admin/players">Gestionar jugadores</Link>
          <Link to="/admin/catalogs">Gestionar catálogos</Link></div>} /></Card>
    </>
  }

  return (
    <GameForm key={`${id}:${revision}`} game={current} maps={catalog.data.maps} factions={catalog.data.factions}
      players={players.data} reload={async () => {
        await game.refetch({ throwOnError: true })
        setRevision((value) => value + 1)
      }} />
  )
}

function GameForm({ game, maps, factions, players, reload }: {
  game?: AdminGame
  maps: AdminMap[]
  factions: AdminFaction[]
  players: PlayerOption[]
  reload: () => Promise<void>
}) {
  const [original] = useState(game)
  const form = useForm<Values>({ defaultValues: initialValues(original) })
  const { control, register, handleSubmit, setError, clearErrors, getValues, setValue, formState } = form
  const { isDirty, isSubmitting, errors } = formState
  const { fields, append, remove } = useFieldArray({ control, name: 'participants' })
  const participants = useWatch({ control, name: 'participants' })
  const simultaneous = participants.filter((row) => row.victoryMethod === 'POINTS').length > 1
  const [problem, setProblem] = useState<HttpError>()
  const [unavailable, setUnavailable] = useState(false)
  const [reloadError, setReloadError] = useState(false)
  const saved = useRef(false)
  const beforeSignOut = useOutletContext<BeforeSignOut>()
  const navigate = useNavigate()
  const client = useQueryClient()
  const blocker = useBlocker(({ currentLocation, nextLocation }) =>
    isDirty && !saved.current && currentLocation.pathname !== nextLocation.pathname)
  useBeforeUnload((event) => {
    if (isDirty && !saved.current) {
      event.preventDefault()
      event.returnValue = ''
    }
  })
  useEffect(() => {
    beforeSignOut.current = () => {
      if (isDirty && !saved.current && !window.confirm('¿Cerrar sesión y descartar los cambios sin guardar?')) return false
      const previous = saved.current
      saved.current = true
      return () => { saved.current = previous }
    }
    return () => { beforeSignOut.current = null }
  }, [beforeSignOut, isDirty])

  const historical = new Map(original?.participants.map((row) => [row.player.id, row.faction.id]))
  const originalMap = original?.map.id
  const conflicting = problem?.problem?.code === 'VERSION_CONFLICT'

  function removeParticipant(index: number) {
    const playerId = getValues(`participants.${index}.playerId`)
    if (playerId) {
      for (const [position, row] of getValues('participants').entries()) {
        if (row.coalitionPartnerPlayerId === playerId) {
          setValue(`participants.${position}.coalitionPartnerPlayerId`, '', { shouldDirty: true })
        }
      }
    }
    remove(index)
  }

  async function submit(values: Values) {
    clearErrors()
    setProblem(undefined)
    setUnavailable(false)
    try {
      const result = await writeJson<AdminGame>(original ? `/admin/games/${original.id}` : '/admin/games',
        original ? 'PUT' : 'POST', toInput(values, original?.version))
      saved.current = true
      client.setQueryData(gameQuery(result.id).queryKey, result)
      await Promise.all([
        client.invalidateQueries({ queryKey: gameKeys, refetchType: 'none' }),
        client.invalidateQueries({ queryKey: publicHistoryKey }),
        client.invalidateQueries({ queryKey: playerStatisticsKey }),
      ])
      if (blocker.state === 'blocked') blocker.reset()
      await navigate(`/admin/games/${result.id}`, { replace: true, state: { warnings: result.warnings } })
    } catch (failure) {
      if (!(failure instanceof HttpError)) {
        setUnavailable(true)
        return
      }
      setProblem(failure)
      for (const error of failure.problem?.errors ?? []) {
        const name = error.field.replace(/\[(\d+)\]/g, '.$1') as FieldPath<Values>
        if (name === 'participants' || !name) continue
        setError(name, { type: 'server', message: error.message })
      }
    }
  }

  return (
    <>
      <PageHeader title={original ? 'Editar partida' : 'Registrar partida'} back={back} />
      {blocker.state === 'blocked' && <Card>
        <p role="alert">Tienes cambios sin guardar.</p>
        <div className="row-actions">
          <button type="button" className="button button--secondary" onClick={blocker.reset} autoFocus>Seguir editando</button>
          <button type="button" className="button button--danger" disabled={isSubmitting}
            onClick={blocker.proceed}>Salir sin guardar</button>
        </div>
      </Card>}
      <div className="game-form-layout">
        <Card>
          <form className="page-stack" onSubmit={(event) => void handleSubmit(submit)(event)}>
            <fieldset className="form-section">
              <legend>Información general</legend>
              <div className="form-fields">
                <Field label="Fecha" error={errors.playedOn?.message}>
                  <input type="date" required {...register('playedOn')} />
                </Field>
                <Field label="Mapa" error={errors.mapId?.message}>
                  <select required {...register('mapId')}>
                    <option value="">Selecciona un mapa</option>
                    {maps.filter((map) => map.active || map.id === originalMap).map((map) =>
                      <option key={map.id} value={map.id}>{map.name}{map.active ? '' : ' (inactivo)'}</option>)}
                  </select>
                </Field>
                <Field label="Duración (minutos)" error={errors.durationMinutes?.message}>
                  <input type="number" min={1} max={2_147_483_647} {...register('durationMinutes')} />
                </Field>
                <Field label="Preparación" error={errors.setupType?.message}>
                  <select {...register('setupType')}>
                    {Object.entries(setupLabels).map(([value, label]) => <option key={value} value={value}>{label}</option>)}
                  </select>
                </Field>
              </div>
            </fieldset>
            <fieldset className="form-section">
              <legend>Participantes y resultados</legend>
              <div className="page-stack">
                {fields.map((row, index) => (
                  <ParticipantFields key={row.id} index={index} form={form} participants={participants}
                    players={players} factions={factions} historical={historical}
                    remove={fields.length > 2 ? () => removeParticipant(index) : undefined} />
                ))}
              </div>
              {fields.length < 6 && <button type="button" className="button button--secondary form-add"
                onClick={() => append(blankParticipant())}>Añadir participante</button>}
              {simultaneous && <label className="check-field form-add">
                <input type="checkbox" {...register('simultaneousPointsConfirmed')} />
                Confirmo que las reglas de esta partida permiten la victoria simultánea por puntos.
              </label>}
            </fieldset>
            <Field label="Notas administrativas (opcional)" error={errors.notes?.message}>
              <textarea maxLength={3000} rows={4} {...register('notes')} />
            </Field>
            {(problem || unavailable) && <div className="inline-error" role="alert">
              <p>{problem?.problem?.detail ?? 'No se pudo guardar la partida.'}</p>
              {!!problem?.problem?.errors?.length && <ul>
                {problem.problem.errors.map((error, index) => <li key={`${error.field}:${index}`}>{error.message}</li>)}
              </ul>}
              {conflicting && <button type="button" className="button button--secondary" onClick={() => {
                if (window.confirm('¿Descartar los cambios locales y cargar la versión actual?')) {
                  setReloadError(false)
                  void reload().catch(() => setReloadError(true))
                }
              }}>Cargar versión actual</button>}
              {reloadError && <p>No se pudo cargar la versión actual. Tu borrador sigue disponible.</p>}
            </div>}
            <div className="row-actions">
              <Link className="button button--secondary" to={original ? `/admin/games/${original.id}` : back.to}>Cancelar</Link>
              <button className="button button--primary" type="submit" disabled={isSubmitting || conflicting}>
                {isSubmitting ? 'Guardando…' : 'Guardar partida'}
              </button>
            </div>
          </form>
        </Card>
        <aside className="card">
          <h2>Antes de guardar</h2>
          <ul className="form-help">
            <li>Registra entre dos y seis participantes y al menos un ganador.</li>
            <li>Deja vacíos la duración y los asientos si se desconocen.</li>
            <li>Para dominación o coalición, selecciona «No contabilizada» como estado de la puntuación.</li>
          </ul>
        </aside>
      </div>
    </>
  )
}

function Field({ label, error, children }: { label: string; error?: string; children: ReactNode }) {
  return <label className="field">{label}{children}{error && <span className="field-error">{error}</span>}</label>
}

function ParticipantFields({ index, form, participants, players, factions, historical, remove }: {
  index: number
  form: UseFormReturn<Values>
  participants: ParticipantDraft[]
  players: PlayerOption[]
  factions: AdminFaction[]
  historical: Map<number, number>
  remove?: () => void
}) {
  const { register, getValues, setValue, formState: { errors } } = form
  const row = participants[index] ?? blankParticipant()
  const fieldErrors = errors.participants?.[index]
  const prefix = `participants.${index}` as const
  const eligibleFactions = factions.filter((faction) => faction.active || faction.id === historical.get(Number(row.playerId)))
  const allies = players.filter((player) => String(player.id) !== row.playerId
    && participants.some((participant) => participant.playerId === String(player.id)))

  return (
    <fieldset className="participant">
      <legend>Participante {index + 1}</legend>
      <div className="form-fields">
        <Field label="Jugador" error={fieldErrors?.playerId?.message}>
          <select required {...register(`${prefix}.playerId`, { onChange: (event) => {
            const currentFactionId = Number(getValues(`${prefix}.factionId`))
            const faction = factions.find((option) => option.id === currentFactionId)
            if (faction && !faction.active && historical.get(Number(event.target.value)) !== faction.id) {
              setValue(`${prefix}.factionId`, '', { shouldDirty: true })
            }
          } })}>
            <option value="">Selecciona a un jugador</option>
            {players.filter((player) => player.active || String(player.id) === row.playerId).map((player) =>
              <option key={player.id} value={player.id}>{player.displayName}{player.active ? '' : ' (inactivo)'}</option>)}
          </select>
        </Field>
        <Field label="Facción" error={fieldErrors?.factionId?.message}>
          <select required {...register(`${prefix}.factionId`)}>
            <option value="">Selecciona una facción</option>
            {eligibleFactions.map((faction) =>
              <option key={faction.id} value={faction.id}>{faction.name}{faction.active ? '' : ' (inactiva)'}</option>)}
          </select>
        </Field>
        <Field label="Asiento (opcional)" error={fieldErrors?.seatOrder?.message}>
          <input type="number" min={1} max={participants.length} {...register(`${prefix}.seatOrder`)} />
        </Field>
        <Field label="Estado de puntuación" error={fieldErrors?.scoreStatus?.message}>
          <select {...register(`${prefix}.scoreStatus`)}>
            {Object.entries(scoreLabels).map(([value, label]) => <option key={value} value={value}>{label}</option>)}
          </select>
        </Field>
        {row.scoreStatus === 'TRACKED' && <Field label="Puntos finales" error={fieldErrors?.finalScore?.message}>
          <input type="number" min={0} max={2_147_483_647} required {...register(`${prefix}.finalScore`)} />
        </Field>}
        <Field label="Victoria" error={fieldErrors?.victoryMethod?.message}>
          <select {...register(`${prefix}.victoryMethod`)}>
            <option value="">Sin victoria</option>
            {Object.entries(victoryLabels).map(([value, label]) => <option key={value} value={value}>{label}</option>)}
          </select>
        </Field>
        <Field label="Aliado de coalición (opcional)" error={fieldErrors?.coalitionPartnerPlayerId?.message}>
          <select required={row.victoryMethod === 'COALITION'} {...register(`${prefix}.coalitionPartnerPlayerId`)}>
            <option value="">Sin aliado</option>
            {allies.map((player) => <option key={player.id} value={player.id}>{player.displayName}</option>)}
          </select>
        </Field>
      </div>
      {remove && <button type="button" className="button button--secondary form-add" onClick={remove}>
        Quitar participante {index + 1}
      </button>}
    </fieldset>
  )
}
