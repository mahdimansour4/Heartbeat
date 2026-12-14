import { cleanup, fireEvent, render, screen } from '@testing-library/react'
import { afterEach, beforeEach, expect, test } from 'vitest'
import App from './App'
import { stubBackend } from './testBackend'

const INCIDENTS = '/api/v1/orgs/org-1/incidents'
const OUTAGE = {
  id: 'inc-1',
  monitorId: 'mon-1',
  startedAt: '2030-01-01T12:00:00Z',
  resolvedAt: '2030-01-01T13:05:00Z',
  cause: 'Connection failed',
}

function renderIncidents(incidents: unknown[], extraRoutes = {}) {
  stubBackend({
    'GET /api/v1/me': { body: { id: 'user-1', email: null } },
    'GET /api/v1/orgs/org-1/monitors': { body: [{ id: 'mon-1', name: 'Website' }] },
    [`GET ${INCIDENTS}`]: { body: incidents },
    ...extraRoutes,
  })
  render(<App />)
}

beforeEach(() => {
  window.location.hash = '#/orgs/org-1/incidents'
})

afterEach(() => {
  cleanup()
  window.location.hash = ''
})

test('incidents_none_saysSo', async () => {
  renderIncidents([])

  expect(await screen.findByText('No incidents so far.')).toBeTruthy()
})

test('incidents_ongoingAndResolved_areToldApart', async () => {
  renderIncidents([{ ...OUTAGE, id: 'inc-2', resolvedAt: null }, OUTAGE])

  expect(await screen.findByText('Ongoing')).toBeTruthy()
  expect(screen.getByText('Resolved')).toBeTruthy()
  expect(screen.getByText(/1 h 5 min/)).toBeTruthy()
})

test('timeline_opened_tellsWhichRegionsSawWhat', async () => {
  renderIncidents([OUTAGE], {
    [`GET ${INCIDENTS}/inc-1`]: {
      body: {
        events: [
          { type: 'OPENED', region: null, message: 'Connection failed', occurredAt: '2030-01-01T12:00:00Z' },
          { type: 'REGION_DOWN', region: 'eu-west', message: 'Connection failed', occurredAt: '2030-01-01T12:00:00Z' },
          { type: 'REGION_UP', region: 'eu-west', message: null, occurredAt: '2030-01-01T13:05:00Z' },
          { type: 'RESOLVED', region: null, message: 'Up again in eu-west', occurredAt: '2030-01-01T13:05:00Z' },
        ],
      },
    },
  })

  fireEvent.click(await screen.findByRole('button', { name: 'Timeline of Website' }))

  expect(await screen.findByText(/eu-west is down: Connection failed/)).toBeTruthy()
  expect(screen.getByText(/eu-west is up again/)).toBeTruthy()
  expect(screen.getByText(/Incident resolved: Up again in eu-west/)).toBeTruthy()
})
