import assert from 'node:assert/strict'
import { performance } from 'node:perf_hooks'

const origin = process.argv[2]
assert.ok(origin, 'Indica la URL de la instalación de prueba')

async function get(path) {
  const response = await fetch(new URL('/api/v1' + path, origin), { signal: AbortSignal.timeout(5000) })
  assert.ok(response.ok, `${path} devolvió HTTP ${response.status}`)
  return response.json()
}

assert.equal((await get('/games')).totalItems, 10_000)
const list = await get('/players?q=Benchmark')
assert.equal(list.totalItems, 120)
const cases = [
  ['/games?from=2024-01-01&to=2024-12-31', 500],
  ['/players?sort=games,desc', 500],
  [`/players/${list.items[0].id}`, 500],
  ['/statistics?from=2024-01-01&to=2024-12-31', 1000],
]

for (const [path, limit] of cases) {
  await Promise.all(Array.from({ length: 10 }, () => get(path)))
  const timings = (await Promise.all(Array.from({ length: 10 }, async () => {
    const workerTimes = []
    for (let iteration = 0; iteration < 10; iteration++) {
      const start = performance.now()
      await get(path)
      workerTimes.push(performance.now() - start)
    }
    return workerTimes
  }))).flat().sort((first, second) => first - second)
  const p95 = timings[Math.ceil(timings.length * 0.95) - 1]
  console.log(`${path}: p95 ${p95.toFixed(1)} ms (objetivo < ${limit} ms)`)
  if (p95 >= limit) process.exitCode = 1
}
