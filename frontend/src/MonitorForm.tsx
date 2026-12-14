import { useState } from 'react'
import type { MonitorSettings } from './api'
import { ErrorMessage, Field, inputClass, primaryButtonClass } from './form'
import { useSubmit } from './useSubmit'

const INTERVALS = [
  { seconds: 30, label: 'Every 30 seconds' },
  { seconds: 60, label: 'Every minute' },
  { seconds: 300, label: 'Every 5 minutes' },
]

const DEFAULTS: MonitorSettings = {
  name: '',
  type: 'HTTP',
  target: '',
  intervalSeconds: 60,
  timeoutMs: 10_000,
  expectedStatus: 200,
  enabled: true,
}

interface Props {
  initial?: MonitorSettings
  onSave: (settings: MonitorSettings) => Promise<void>
  onCancel: () => void
}

export function MonitorForm({ initial = DEFAULTS, onSave, onCancel }: Props) {
  const [name, setName] = useState(initial.name)
  const [target, setTarget] = useState(initial.target)
  const [intervalSeconds, setIntervalSeconds] = useState(initial.intervalSeconds)
  const [timeoutMs, setTimeoutMs] = useState(String(initial.timeoutMs))
  const [expectedStatus, setExpectedStatus] = useState(String(initial.expectedStatus))
  const [enabled, setEnabled] = useState(initial.enabled)
  const { submit, saving, fieldErrors, formError } = useSubmit(() =>
    onSave({
      name,
      type: initial.type,
      target,
      intervalSeconds,
      timeoutMs: Number(timeoutMs),
      expectedStatus: Number(expectedStatus),
      enabled,
    }),
  )

  return (
    <form onSubmit={submit} className="space-y-4 rounded-md border border-slate-200 bg-white p-4">
      <Field label="Name" value={name} onChange={setName} error={fieldErrors.name} />
      <Field
        label="URL"
        placeholder="https://example.com/health"
        value={target}
        onChange={setTarget}
        error={fieldErrors.target}
      />
      <div className="grid gap-4 sm:grid-cols-3">
        <label className="block text-sm">
          <span className="font-medium">Check</span>
          <select
            value={intervalSeconds}
            onChange={(event) => setIntervalSeconds(Number(event.target.value))}
            className={inputClass}
          >
            {INTERVALS.map(({ seconds, label }) => (
              <option key={seconds} value={seconds}>
                {label}
              </option>
            ))}
          </select>
        </label>
        <Field
          label="Timeout (ms)"
          type="number"
          min={1000}
          max={20000}
          value={timeoutMs}
          onChange={setTimeoutMs}
          error={fieldErrors.timeoutMs}
        />
        <Field
          label="Expected status"
          type="number"
          min={200}
          max={599}
          value={expectedStatus}
          onChange={setExpectedStatus}
          error={fieldErrors.expectedStatus}
        />
      </div>
      <label className="flex items-center gap-2 text-sm">
        <input type="checkbox" checked={enabled} onChange={(event) => setEnabled(event.target.checked)} />
        Enabled
      </label>
      {formError && <ErrorMessage>{formError}</ErrorMessage>}
      <div className="flex gap-3">
        <button type="submit" disabled={saving} className={primaryButtonClass}>
          Save monitor
        </button>
        <button type="button" onClick={onCancel} className="text-sm underline">
          Cancel
        </button>
      </div>
    </form>
  )
}
