import { vi } from 'vitest'

/** Answers fetches by "METHOD path"; anything unexpected fails like an unreachable server. */
export function stubBackend(routes: Record<string, { status?: number; body?: unknown }>) {
  const fetchStub = vi.fn(async (path: string, init?: RequestInit) => {
    const route = routes[`${init?.method ?? 'GET'} ${path}`]
    if (!route) throw new TypeError('Failed to fetch')
    const { status = 200, body } = route
    return new Response(body === undefined ? null : JSON.stringify(body), { status })
  })
  vi.stubGlobal('fetch', fetchStub)
  return fetchStub
}
