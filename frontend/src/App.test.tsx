import { cleanup, fireEvent, render, screen } from '@testing-library/react'
import { afterEach, beforeEach, expect, test, vi } from 'vitest'
import App from './App'

const USER = { id: 'user-1', email: 'octocat@example.com' }
const ACME = { id: 'org-1', name: 'Acme', slug: 'acme', plan: 'FREE', role: 'OWNER' }

/** Answers fetches by "METHOD path"; anything unexpected fails like an unreachable server. */
function stubBackend(routes: Record<string, { status?: number; body?: unknown }>) {
  const fetchStub = vi.fn(async (path: string, init?: RequestInit) => {
    const route = routes[`${init?.method ?? 'GET'} ${path}`]
    if (!route) throw new TypeError('Failed to fetch')
    const { status = 200, body } = route
    return new Response(body === undefined ? null : JSON.stringify(body), { status })
  })
  vi.stubGlobal('fetch', fetchStub)
  return fetchStub
}

function createOrganization(name: string, slug: string) {
  fireEvent.change(screen.getByLabelText(/^Name/), { target: { value: name } })
  fireEvent.change(screen.getByLabelText(/^Slug/), { target: { value: slug } })
  fireEvent.click(screen.getByRole('button', { name: 'Create organization' }))
}

beforeEach(() => {
  document.cookie = 'XSRF-TOKEN=csrf-123'
})

afterEach(() => {
  cleanup()
  window.history.replaceState(null, '', '/')
})

test('app_notLoggedIn_offersGitHubLogin', async () => {
  stubBackend({ 'GET /api/v1/me': { status: 401 } })
  render(<App />)

  const link = await screen.findByRole('link', { name: 'Continue with GitHub' })
  expect(link.getAttribute('href')).toBe('/oauth2/authorization/github')
  expect(screen.queryByRole('alert')).toBeNull()
})

test('app_loginFailed_saysSo', async () => {
  window.history.replaceState(null, '', '/?error=login')
  stubBackend({ 'GET /api/v1/me': { status: 401 } })
  render(<App />)

  expect((await screen.findByRole('alert')).textContent).toContain('GitHub login didn’t complete')
})

test('app_serverError_doesNotLookLoggedOut', async () => {
  stubBackend({ 'GET /api/v1/me': { status: 500 } })
  render(<App />)

  expect(await screen.findByText(/can’t be reached/)).toBeTruthy()
  expect(screen.queryByRole('link')).toBeNull()
})

test('organizations_loggedIn_areListed', async () => {
  stubBackend({ 'GET /api/v1/me': { body: USER }, 'GET /api/v1/orgs': { body: [ACME] } })
  render(<App />)

  expect(await screen.findByText('/acme')).toBeTruthy()
  expect(screen.getByText('octocat@example.com')).toBeTruthy()
})

test('createOrganization_valid_sendsCsrfHeaderAndShowsIt', async () => {
  const fetchStub = stubBackend({
    'GET /api/v1/me': { body: USER },
    'GET /api/v1/orgs': { body: [] },
    'POST /api/v1/orgs': { status: 201, body: ACME },
  })
  render(<App />)
  await screen.findByText(/no organizations yet/)

  createOrganization('Acme', 'acme')

  expect(await screen.findByText('/acme')).toBeTruthy()
  const post = fetchStub.mock.calls.find(([, init]) => init?.method === 'POST')
  expect(post?.[1]?.headers).toMatchObject({ 'X-XSRF-TOKEN': 'csrf-123' })
  expect(post?.[1]?.body).toBe(JSON.stringify({ name: 'Acme', slug: 'acme' }))
})

test.each([
  ['slugTaken', { status: 409, body: { detail: "Slug 'acme' is already taken" } }, "Slug 'acme' is already taken"],
  ['invalidSlug', { status: 400, body: { detail: 'Invalid', errors: { slug: 'must be lowercase' } } }, 'must be lowercase'],
])('createOrganization_%s_showsTheReason', async (_case, response, message) => {
  stubBackend({
    'GET /api/v1/me': { body: USER },
    'GET /api/v1/orgs': { body: [] },
    'POST /api/v1/orgs': response,
  })
  render(<App />)
  await screen.findByText(/no organizations yet/)

  createOrganization('Acme', 'acme')

  expect(await screen.findByText(message)).toBeTruthy()
})

test('logout_loggedIn_returnsToLogin', async () => {
  stubBackend({
    'GET /api/v1/me': { body: USER },
    'GET /api/v1/orgs': { body: [ACME] },
    'POST /api/v1/auth/logout': { status: 204 },
  })
  render(<App />)

  fireEvent.click(await screen.findByRole('button', { name: 'Log out' }))

  expect(await screen.findByRole('link', { name: 'Continue with GitHub' })).toBeTruthy()
})
