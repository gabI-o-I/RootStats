export function FilterSelect({ label, name, selected, choices }: {
  label: string
  name: string
  selected: string | null
  choices: { id: number; name: string }[]
}) {
  const hasChoice = choices.some(({ id }) => String(id) === selected)
  return (
    <label className="field">{label}
      <select name={name} defaultValue={selected ?? ''}>
        <option value="">Cualquiera</option>
        {selected && !hasChoice && <option value={selected}>Selección {selected}</option>}
        {choices.map(({ id, name: text }) => <option key={id} value={id}>{text}</option>)}
      </select>
    </label>
  )
}
