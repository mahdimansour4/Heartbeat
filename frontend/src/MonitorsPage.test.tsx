import { cleanup, fireEvent, render, screen, waitFor } from '@testing-library/react'
import { afterEach, beforeEach, expect, test, vi } from 'vitest'
import App from './App'
import { stubBackend } from './testBackend'

const ORG = { id: 'org-1', name: 'Acme', slug: 'acme', plan: 'FREE', role: 'OWNER' }
const SITE = {
  id: 'mon-1',
  name: 'Website',
  type: 'HTTP',
  target: 'https://example.com',
  intervalSeconds: 60,
  timeoutMs: 10000,
  expectedStatus: 200,
  enabled: true,
}
const MONITORS = '/api/v1/orgs/org-1/monitors'

function renderMonitors(monitors: unknown[], extraRoutes = {}, role = 'OWNER') {
  const fetchStub = stubBackend({
    'GET /api/v1/me': { body: { id: 'user-1', email: null } },
    'GET /api/v1/orgs/org-1': { body: { ...ORG, role } },
    [`GET ${MONITORS}`]: { body: monitors },
    ...extraRoutes,
  })
  render(<App />)
  return fetchStub
}

beforeEach(() => {
  window.location.hash = '#/orgs/org-1'
})

afterEach(() => {
  cleanup()
  window.location.hash = ''
})

test('monitors_member_canOnlyView', async () => {
  renderMonitors([{ ...SITE, enabled: false }], {}, 'MEMBER')

  expect(await screen.findByText('https://example.com')).toBeTruthy()
  expect(screen.getByText('Paused')).toBeTruthy()
  expect(screen.queryByRole('button', { name: /Add|Edit|Delete/ })).toBeNull()
})

test('addMonitor_valid_sendsNumbersAndShowsIt', async () => {
  const fetchStub = renderMonitors([], { [`POST ${MONITORS}`]: { status: 201, body: SITE } })
  fireEvent.click(await screen.findByRole('button', { name: 'Add monitor' }))
  fireEvent.change(screen.getByLabelText('Name'), { target: { value: 'Website' } })
  fireEvent.change(screen.getByLabelText('URL'), { target: { value: 'https://example.com' } })
  fireEvent.click(screen.getByRole('button', { name: 'Save monitor' }))

  expect(await screen.findByRole('button', { name: 'Edit Website' })).toBeTruthy()
  const { id: _id, ...settings } = SITE
  const post = fetchStub.mock.calls.find(([, init]) => init?.method === 'POST')
  expect(JSON.parse(String(post?.[1]?.body))).toEqual(settings)
})

test('addMonitor_blockedTarget_showsTheReasonAndKeepsTheForm', async () => {
  renderMonitors([], {
    [`POST ${MONITORS}`]: { status: 400, body: { errors: { target: 'must point to a public address' } } },
  })
  fireEvent.click(await screen.findByRole('button', { name: 'Add monitor' }))
  fireEvent.change(screen.getByLabelText('Name'), { target: { value: 'Router' } })
  fireEvent.change(screen.getByLabelText('URL'), { target: { value: 'http://192.168.1.1' } })
  fireEvent.click(screen.getByRole('button', { name: 'Save monitor' }))

  expect(await screen.findByText('must point to a public address')).toBeTruthy()
  expect(screen.getByDisplayValue('Router')).toBeTruthy()
})

test('editMonitor_saved_showsTheNewSettings', async () => {
  renderMonitors([SITE], { [`PUT ${MONITORS}/mon-1`]: { body: { ...SITE, name: 'Shop' } } })
  fireEvent.click(await screen.findByRole('button', { name: 'Edit Website' }))
  expect(screen.getByDisplayValue('https://example.com')).toBeTruthy()
  fireEvent.click(screen.getByRole('button', { name: 'Save monitor' }))

  expect(await screen.findByText('Shop')).toBeTruthy()
})

test('deleteMonitor_onlyAfterConfirmation', async () => {
  const fetchStub = renderMonitors([SITE], { [`DELETE ${MONITORS}/mon-1`]: { status: 204 } })
  const confirm = vi.spyOn(window, 'confirm').mockReturnValueOnce(false).mockReturnValueOnce(true)
  const button = await screen.findByRole('button', { name: 'Delete Website' })

  fireEvent.click(button)
  expect(fetchStub.mock.calls.some(([, init]) => init?.method === 'DELETE')).toBe(false)

  fireEvent.click(button)
  await waitFor(() => expect(screen.queryByText('Website')).toBeNull())
  expect(confirm).toHaveBeenCalledTimes(2)
})

test('monitors_unknownOrganization_showsTheError', async () => {
  renderMonitors([], { 'GET /api/v1/orgs/org-1': { status: 404, body: { detail: 'Organization not found' } } })

  expect((await screen.findByRole('alert')).textContent).toBe('Organization not found')
})
