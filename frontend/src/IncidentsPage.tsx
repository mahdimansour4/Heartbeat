import { useCallback, useState } from 'react'
import { api, type Incident, type IncidentEvent } from './api'
import { ErrorMessage } from './form'
import { OrganizationNav } from './OrganizationNav'
import { usePolling } from './usePolling'

export function IncidentsPage({ organizationId }: { organizationId: string }) {
  const load = useCallback(async () => {
    const [incidents, monitors] = await Promise.all([api.incidents(organizationId), api.monitors(organizationId)])
    return { incidents, names: new Map(monitors.map((monitor) => [monitor.id, monitor.name])) }
  }, [organizationId])
  const { data, error } = usePolling(load)

  return (
    <>
      <OrganizationNav organizationId={organizationId} current="incidents" />
      <h1 className="text-xl font-semibold">Incidents</h1>
      {error && <ErrorMessage>{error}</ErrorMessage>}
      {data?.incidents.length === 0 && <p className="mt-4 text-slate-600">No incidents so far.</p>}
      <ul className="mt-4 space-y-2">
        {data?.incidents.map((incident) => (
          <li key={incident.id} className="rounded-md border border-slate-200 bg-white px-4 py-3">
            <IncidentCard
              organizationId={organizationId}
              incident={incident}
              monitorName={data.names.get(incident.monitorId) ?? 'Deleted monitor'}
            />
          </li>
        ))}
      </ul>
    </>
  )
}

interface CardProps {
  organizationId: string
  incident: Incident
  monitorName: string
}

function IncidentCard({ organizationId, incident, monitorName }: CardProps) {
  const [expanded, setExpanded] = useState(false)

  return (
    <>
      <div className="flex items-center justify-between gap-4">
        <div>
          <p className="font-medium">
            {monitorName}{' '}
            <span className={incident.resolvedAt ? 'text-green-700' : 'text-red-700'}>
              {incident.resolvedAt ? 'Resolved' : 'Ongoing'}
            </span>
          </p>
          <p className="text-sm text-slate-500">
            {incident.cause} · {new Date(incident.startedAt).toLocaleString()} · {duration(incident)}
          </p>
        </div>
        <button
          type="button"
          onClick={() => setExpanded(!expanded)}
          aria-expanded={expanded}
          aria-label={`Timeline of ${monitorName}`}
          className="text-sm underline"
        >
          Timeline
        </button>
      </div>
      {expanded && <Timeline organizationId={organizationId} incidentId={incident.id} />}
    </>
  )
}

function Timeline({ organizationId, incidentId }: { organizationId: string; incidentId: string }) {
  const load = useCallback(() => api.incidentTimeline(organizationId, incidentId), [organizationId, incidentId])
  const { data: events, error } = usePolling(load)

  return (
    <>
      {error && <ErrorMessage>{error}</ErrorMessage>}
      <ol className="mt-3 space-y-1 border-l-2 border-slate-200 pl-4 text-sm">
        {events?.map((event, index) => (
          <li key={index}>
            <span className="text-slate-500">{new Date(event.occurredAt).toLocaleTimeString()}</span> {describe(event)}
          </li>
        ))}
      </ol>
    </>
  )
}

function describe({ type, region, message }: IncidentEvent): string {
  switch (type) {
    case 'OPENED':
      return `Incident opened: ${message}`
    case 'REGION_DOWN':
      return `${region} is down: ${message}`
    case 'REGION_UP':
      return `${region} is up again`
    case 'RESOLVED':
      return `Incident resolved: ${message}`
  }
}

function duration({ startedAt, resolvedAt }: Incident): string {
  const end = resolvedAt ? new Date(resolvedAt) : new Date()
  const minutes = Math.round((end.getTime() - new Date(startedAt).getTime()) / 60_000)
  if (minutes < 1) return 'under a minute'
  if (minutes < 60) return `${minutes} min`
  return `${Math.floor(minutes / 60)} h ${minutes % 60} min`
}
