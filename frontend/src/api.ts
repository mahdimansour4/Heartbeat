export interface User {
  id: string
  email: string | null
}

export interface Organization {
  id: string
  name: string
  slug: string
  plan: 'FREE'
  role: 'OWNER' | 'ADMIN' | 'MEMBER'
}

export interface MonitorSettings {
  name: string
  type: 'HTTP'
  target: string
  intervalSeconds: number
  timeoutMs: number
  expectedStatus: number
  enabled: boolean
}

export interface Monitor extends MonitorSettings {
  id: string
}

export interface CheckResult {
  monitorId: string
  region: string
  time: string
  success: boolean
  statusCode: number | null
  responseTimeMs: number | null
  error: string | null
}

export interface Incident {
  id: string
  monitorId: string
  startedAt: string
  resolvedAt: string | null
  cause: string
}

export interface IncidentEvent {
  type: 'OPENED' | 'REGION_DOWN' | 'REGION_UP' | 'RESOLVED'
  region: string | null
  message: string | null
  occurredAt: string
}

/** An RFC 7807 problem returned by the backend. */
export class ApiError extends Error {
  readonly status: number
  readonly fieldErrors: Record<string, string>

  constructor(status: number, message: string, fieldErrors: Record<string, string> = {}) {
    super(message)
    this.status = status
    this.fieldErrors = fieldErrors
  }
}

/** The backend rejects writes that do not echo this cookie in a header, which blocks cross-site forgery. */
function csrfToken(): string {
  return document.cookie.match(/(?:^|; )XSRF-TOKEN=([^;]*)/)?.[1] ?? ''
}

async function request<T>(path: string, method = 'GET', body?: unknown): Promise<T> {
  const response = await fetch(`/api/v1${path}`, {
    method,
    headers: {
      ...(method === 'GET' ? {} : { 'X-XSRF-TOKEN': csrfToken() }),
      ...(body === undefined ? {} : { 'Content-Type': 'application/json' }),
    },
    body: body === undefined ? undefined : JSON.stringify(body),
  })
  if (!response.ok) {
    const problem = await response.json().catch(() => ({}))
    throw new ApiError(response.status, problem.detail ?? `Request failed (${response.status})`, problem.errors)
  }
  return response.status === 204 ? (undefined as T) : response.json()
}

export const api = {
  me: () => request<User>('/me'),
  organizations: () => request<Organization[]>('/orgs'),
  createOrganization: (name: string, slug: string) => request<Organization>('/orgs', 'POST', { name, slug }),
  organization: (orgId: string) => request<Organization>(`/orgs/${orgId}`),
  monitors: (orgId: string) => request<Monitor[]>(`/orgs/${orgId}/monitors`),
  latestResults: (orgId: string) => request<CheckResult[]>(`/orgs/${orgId}/latest-check-results`),
  incidents: (orgId: string) => request<Incident[]>(`/orgs/${orgId}/incidents`),
  openIncidents: (orgId: string) => request<Incident[]>(`/orgs/${orgId}/incidents?open=true`),
  incidentTimeline: async (orgId: string, id: string) =>
    (await request<{ events: IncidentEvent[] }>(`/orgs/${orgId}/incidents/${id}`)).events,
  createMonitor: (orgId: string, settings: MonitorSettings) =>
    request<Monitor>(`/orgs/${orgId}/monitors`, 'POST', settings),
  updateMonitor: (orgId: string, id: string, settings: MonitorSettings) =>
    request<Monitor>(`/orgs/${orgId}/monitors/${id}`, 'PUT', settings),
  deleteMonitor: (orgId: string, id: string) => request<void>(`/orgs/${orgId}/monitors/${id}`, 'DELETE'),
  logout: () => request<void>('/auth/logout', 'POST'),
}
