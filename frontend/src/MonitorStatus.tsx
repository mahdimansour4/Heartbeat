import type { CheckResult, Monitor } from './api'

interface Props {
  monitor: Monitor
  result: CheckResult | undefined
}

export function MonitorStatus({ monitor, result }: Props) {
  if (!monitor.enabled) return <p className="text-sm text-slate-500">Paused</p>
  if (!result) return <p className="text-sm text-slate-500">Waiting for a result</p>

  const checkedAt = new Date(result.time).toLocaleTimeString()
  return (
    <p className="text-sm">
      <span className={result.success ? 'font-medium text-green-700' : 'font-medium text-red-700'}>
        {result.success ? 'Up' : 'Down'}
      </span>
      <span className="text-slate-500">
        {result.success ? ` · ${result.responseTimeMs} ms` : ` · ${result.error}`} · {checkedAt}
      </span>
    </p>
  )
}
