import type { ReactNode } from 'react'

interface Column<T> {
  title: string
  render: (row: T) => ReactNode
}

export function DataTable<T extends { id: number }>({ label, columns, rows }: {
  label: string
  columns: readonly Column<T>[]
  rows: readonly T[]
}) {
  return (
    <div className="table-scroll" role="region" tabIndex={0} aria-label={label}>
      <table>
        <caption className="visually-hidden">{label}</caption>
        <thead>
          <tr>{columns.map((column) => <th key={column.title} scope="col">{column.title}</th>)}</tr>
        </thead>
        <tbody>
          {rows.map((row) => (
            <tr key={row.id}>{columns.map((column) => <td key={column.title}>{column.render(row)}</td>)}</tr>
          ))}
        </tbody>
      </table>
    </div>
  )
}
