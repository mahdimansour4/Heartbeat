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
    'GET /api/v1/orgs/org-1/latest-check-results': { body: [] },
    'GET /api/v1/orgs/org-1/incidents?open=true': { body: [] },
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

test('monitorStatus_regionsDisagree_isNotCalledDown', async () => {
  const result = { monitorId: 'mon-1', time: '2030-01-01T12:00:00Z', statusCode: null, responseTimeMs: null, error: null }
  renderMonitors([SITE], {
    'GET /api/v1/orgs/org-1/latest-check-results': {
      body: [
        { ...result, region: 'eu-west', success: true, statusCode: 200, responseTimeMs: 42 },
        { ...result, region: 'us-east', success: false, error: 'Connection failed' },
      ],
    },
  })

  expect(await screen.findByText('Failing in 1 of 2 regions')).toBeTruthy()
  expect(screen.getByText(/eu-west: 42 ms/)).toBeTruthy()
  expect(screen.getByText(/us-east: Connection failed/)).toBeTruthy()
  expect(screen.queryByText('Down')).toBeNull()
})

test('monitorStatus_openIncident_isDown', async () => {
  renderMonitors([SITE], {
    'GET /api/v1/orgs/org-1/incidents?open=true': {
      body: [{ id: 'inc-1', monitorId: 'mon-1', startedAt: '2030-01-01T12:00:00Z', resolvedAt: null, cause: 'x' }],
    },
  })

  expect(await screen.findByText('Down')).toBeTruthy()
})

test('monitorStatus_whilePageIsOpen_keepsRefreshing', async () => {
  vi.useFakeTimers({ shouldAdvanceTime: true })
  try {
    const fetchStub = renderMonitors([SITE])
    await screen.findByText('Waiting for a result')
    const polls = () => fetchStub.mock.calls.filter(([path]) => path.endsWith('/latest-check-results')).length
    const before = polls()

    await vi.advanceTimersByTimeAsync(5_000)
    expect(polls()).toBe(before + 1)

    cleanup()
    await vi.advanceTimersByTimeAsync(20_000)
    expect(polls()).toBe(before + 1)
  } finally {
    vi.useRealTimers()
  }
})
