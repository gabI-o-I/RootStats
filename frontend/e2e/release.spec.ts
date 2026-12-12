import { expect, test } from '@playwright/test'
import AxeBuilder from '@axe-core/playwright'

test('registra y consulta una partida a través del despliegue HTTPS', async ({ page, request, browser, baseURL }) => {
  const username = process.env.ROOTSTATS_ADMIN_USERNAME
  const password = process.env.ROOTSTATS_ADMIN_PASSWORD
  if (!username || !password) throw new Error('Define las credenciales de la cuenta de prueba de la base aislada.')

  const anonymous = await browser.newContext({ baseURL, ignoreHTTPSErrors: new URL(baseURL!).hostname === 'localhost' })
  try {
    const visitor = await anonymous.newPage()
    const gameDate = '2024-03-15'
    const suffix = Date.now().toString(36)
    const winner = `E2E Alicia ${suffix}`
    const opponent = `E2E Bruno ${suffix}`
    const privateNote = `Nota administrativa ${suffix}`

    expect((await request.get('/api/v1/admin/players')).status()).toBe(401)
    expect((await request.get('/assets/missing.js')).status()).toBe(404)
    const missingApi = await request.get('/api/v1/games/2147483647')
    expect(missingApi.status()).toBe(404)
    expect(missingApi.headers()['content-type']).toMatch(/application\/(problem\+)?json/)

    await page.goto('/admin/players')
    await expect(page).toHaveURL(/\/login\?returnTo=/)
    await page.getByLabel('Usuario').fill(username)
    await page.getByLabel('Contraseña').fill(password)
    await page.getByRole('button', { name: 'Iniciar sesión' }).click()
    await expect(page).toHaveURL(/\/admin\/players$/)
    const session = (await page.context().cookies()).find((cookie) => cookie.name === 'JSESSIONID')
    expect(session).toMatchObject({ secure: true, httpOnly: true, sameSite: 'Lax' })
    const withoutCsrf = await page.request.post('/api/v1/admin/players', { data: { displayName: 'Sin CSRF' } })
    expect(withoutCsrf.status()).toBe(403)

    for (const name of [winner, opponent]) {
      await page.getByRole('button', { name: 'Nuevo jugador' }).click()
      await page.getByLabel('Alias').fill(name)
      await page.getByRole('button', { name: 'Guardar cambios' }).click()
      await expect(page.getByRole('cell', { name, exact: true })).toBeVisible()
    }

    await page.goto('/admin/games/new')
    await page.getByLabel('Fecha', { exact: true }).fill(gameDate)
    await page.getByLabel('Mapa').selectOption({ label: 'Bosque de otoño' })
    await page.getByLabel('Duración (minutos)').fill('90')
    const first = page.getByRole('group', { name: 'Participante 1', exact: true })
    const second = page.getByRole('group', { name: 'Participante 2', exact: true })
    await first.getByLabel('Jugador').selectOption({ label: winner })
    await first.getByLabel('Facción').selectOption({ label: 'Marquesado' })
    await first.getByLabel('Estado de puntuación').selectOption('TRACKED')
    await first.getByLabel('Puntos finales').fill('31')
    await first.getByRole('combobox', { name: 'Victoria', exact: true }).selectOption('POINTS')
    await second.getByLabel('Jugador').selectOption({ label: opponent })
    await second.getByLabel('Facción').selectOption({ label: 'Dinastías del Nido' })
    await second.getByLabel('Puntos finales').fill('0')
    await page.getByLabel('Notas administrativas (opcional)').fill(privateNote)
    await page.getByRole('button', { name: 'Guardar partida' }).click()
    await expect(page).toHaveURL(/\/admin\/games\/\d+$/)
    const publicGame = new URL(page.url()).pathname.replace('/admin', '')
    await expect(page.getByText(privateNote)).toBeVisible()

    const publicResponse = await visitor.goto(publicGame)
    expect(publicResponse?.headers()['strict-transport-security']).toContain('max-age=')
    expect(publicResponse?.headers()['content-security-policy']).toContain("frame-ancestors 'none'")
    await expect(visitor.getByRole('link', { name: winner, exact: true })).toBeVisible()
    await expect(visitor.getByText(privateNote)).toHaveCount(0)
    expect(await (await visitor.request.get(`/api/v1${publicGame}`)).text()).not.toContain(privateNote)
    await visitor.getByRole('link', { name: winner, exact: true }).click()
    await expect(visitor).toHaveURL(/\/players\/\d+$/)
    await expect(visitor.getByRole('heading', { name: winner })).toBeVisible()
    await visitor.reload()
    await expect(visitor.getByRole('heading', { name: winner })).toBeVisible()

    await visitor.setViewportSize({ width: 360, height: 800 })
    await visitor.goto(`/statistics?from=${gameDate}&to=${gameDate}`)
    await visitor.keyboard.press('Tab')
    await expect(visitor.getByRole('link', { name: 'Saltar al contenido' })).toBeFocused()
    await expect(visitor.getByRole('heading', { name: 'Actividad mensual' })).toBeVisible()
    await visitor.getByText('Ver tabla de actividad').click()
    await expect(visitor.getByRole('table', { name: 'Actividad mensual' })).toBeVisible()
    expect(await visitor.evaluate(() => document.documentElement.scrollWidth)).toBe(360)
    const accessibility = await new AxeBuilder({ page: visitor }).withTags(['wcag2a', 'wcag2aa', 'wcag21aa']).analyze()
    expect(accessibility.violations).toEqual([])

    await page.getByRole('button', { name: 'Anular partida' }).click()
    await page.getByLabel('Motivo').fill('Comprobación automatizada de anulación')
    await page.getByRole('button', { name: 'Confirmar anulación' }).click()
    await expect(page.getByText('Anulada', { exact: true })).toBeVisible()
    expect((await visitor.request.get(`/api/v1${publicGame}`)).status()).toBe(404)
    await visitor.reload()
    await expect(visitor.getByText('No hay partidas completadas para estos filtros.')).toBeVisible()

    await page.getByRole('button', { name: 'Cerrar sesión' }).click()
    await expect(page).not.toHaveURL(/\/admin/)
    expect((await page.request.get('/api/v1/admin/players')).status()).toBe(401)
  } finally {
    await anonymous.close()
  }
})
