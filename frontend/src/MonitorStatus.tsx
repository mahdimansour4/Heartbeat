import type { CheckResult, Monitor } from './api'

interface Props {
  monitor: Monitor
  /** The latest result of each region. */
  results: CheckResult[]
  hasOpenIncident: boolean
}

export function MonitorStatus({ monitor, results, hasOpenIncident }: Props) {
  if (!monitor.enabled) return <p className="text-sm text-slate-500">Paused</p>
  if (results.length === 0 && !hasOpenIncident) {
    return <p className="text-sm text-slate-500">Waiting for a result</p>
  }
  return (
    <div className="text-sm">
      <Headline results={results} hasOpenIncident={hasOpenIncident} />
      <ul className="text-slate-500">
        {results.map((result) => (
          <li key={result.region}>
            {result.region}: {result.success ? `${result.responseTimeMs} ms` : result.error} ·{' '}
            {new Date(result.time).toLocaleTimeString()}
          </li>
        ))}
      </ul>
    </div>
  )
}

/** Only an incident means down. A failure that too few regions share is shown, but not called an outage. */
function Headline({ results, hasOpenIncident }: Omit<Props, 'monitor'>) {
  if (hasOpenIncident) return <p className="font-medium text-red-700">Down</p>
  const failing = results.filter((result) => !result.success).length
  if (failing === 0) return <p className="font-medium text-green-700">Up</p>
  return (
    <p className="font-medium text-amber-700">
      Failing in {failing} of {results.length} {results.length === 1 ? 'region' : 'regions'}
    </p>
  )
}
