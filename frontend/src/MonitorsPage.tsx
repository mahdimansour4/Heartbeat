import { useCallback, useEffect, useState } from 'react'
import { api, type CheckResult, type Monitor, type MonitorSettings, type Organization } from './api'
import { ErrorMessage, primaryButtonClass } from './form'
import { MonitorForm } from './MonitorForm'
import { MonitorStatus } from './MonitorStatus'
import { OrganizationNav } from './OrganizationNav'
import { usePolling } from './usePolling'

interface Loaded {
  organization: Organization
  monitors: Monitor[]
}

export function MonitorsPage({ organizationId }: { organizationId: string }) {
  const [loaded, setLoaded] = useState<Loaded>()
  const [editing, setEditing] = useState<'new' | Monitor['id']>()
  const [error, setError] = useState<string>()
  const { data: status } = usePolling(
    useCallback(async () => {
      const [results, incidents] = await Promise.all([
        api.latestResults(organizationId),
        api.openIncidents(organizationId),
      ])
      return { results, downMonitors: new Set(incidents.map((incident) => incident.monitorId)) }
    }, [organizationId]),
  )

  useEffect(() => {
    Promise.all([api.organization(organizationId), api.monitors(organizationId)]).then(
      ([organization, monitors]) => setLoaded({ organization, monitors }),
      (cause: Error) => setError(cause.message),
    )
  }, [organizationId])

  function changeMonitors(change: (monitors: Monitor[]) => Monitor[]) {
    setLoaded((current) => current && { ...current, monitors: change(current.monitors) })
  }

  async function create(settings: MonitorSettings) {
    const created = await api.createMonitor(organizationId, settings)
    changeMonitors((monitors) => [...monitors, created])
    setEditing(undefined)
  }

  async function update(id: string, settings: MonitorSettings) {
    const updated = await api.updateMonitor(organizationId, id, settings)
    changeMonitors((monitors) => monitors.map((monitor) => (monitor.id === id ? updated : monitor)))
    setEditing(undefined)
  }

  function remove(monitor: Monitor) {
    if (!window.confirm(`Delete the monitor “${monitor.name}”?`)) return
    setError(undefined)
    api.deleteMonitor(organizationId, monitor.id).then(
      () => changeMonitors((monitors) => monitors.filter(({ id }) => id !== monitor.id)),
      (cause: Error) => setError(cause.message),
    )
  }

  const canEdit = loaded !== undefined && loaded.organization.role !== 'MEMBER'

  return (
    <>
      <OrganizationNav organizationId={organizationId} current="monitors" />
      {error && <ErrorMessage>{error}</ErrorMessage>}
      {loaded && (
        <>
          <div className="mt-2 flex items-center justify-between">
            <h1 className="text-xl font-semibold">{loaded.organization.name} monitors</h1>
            {canEdit && editing !== 'new' && (
              <button type="button" onClick={() => setEditing('new')} className={primaryButtonClass}>
                Add monitor
              </button>
            )}
          </div>
          {editing === 'new' && (
            <div className="mt-4">
              <MonitorForm onSave={create} onCancel={() => setEditing(undefined)} />
            </div>
          )}
          {loaded.monitors.length === 0 && editing !== 'new' && (
            <p className="mt-4 text-slate-600">No monitors yet.</p>
          )}
          <ul className="mt-4 space-y-2">
            {loaded.monitors.map((monitor) => (
              <li key={monitor.id}>
                {editing === monitor.id ? (
                  <MonitorForm
                    initial={monitor}
                    onSave={(settings) => update(monitor.id, settings)}
                    onCancel={() => setEditing(undefined)}
                  />
                ) : (
                  <MonitorRow
                    monitor={monitor}
                    results={status?.results.filter((result) => result.monitorId === monitor.id) ?? []}
                    hasOpenIncident={status?.downMonitors.has(monitor.id) ?? false}
                    canEdit={canEdit}
                    onEdit={() => setEditing(monitor.id)}
                    onDelete={() => remove(monitor)}
                  />
                )}
              </li>
            ))}
          </ul>
        </>
      )}
    </>
  )
}

interface RowProps {
  monitor: Monitor
  results: CheckResult[]
  hasOpenIncident: boolean
  canEdit: boolean
  onEdit: () => void
  onDelete: () => void
}

function MonitorRow({ monitor, results, hasOpenIncident, canEdit, onEdit, onDelete }: RowProps) {
  return (
    <div className="flex items-center justify-between gap-4 rounded-md border border-slate-200 bg-white px-4 py-3">
      <div className="min-w-0">
        <p className="font-medium">{monitor.name}</p>
        <p className="truncate text-sm text-slate-500">{monitor.target}</p>
        <MonitorStatus monitor={monitor} results={results} hasOpenIncident={hasOpenIncident} />
      </div>
      {canEdit && (
        <div className="flex shrink-0 gap-3 text-sm">
          <button type="button" onClick={onEdit} aria-label={`Edit ${monitor.name}`} className="underline">
            Edit
          </button>
          <button
            type="button"
            onClick={onDelete}
            aria-label={`Delete ${monitor.name}`}
            className="text-red-700 underline"
          >
            Delete
          </button>
        </div>
      )}
    </div>
  )
}
