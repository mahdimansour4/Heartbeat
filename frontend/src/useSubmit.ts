import { useState, type FormEvent } from 'react'
import { ApiError } from './api'

/** Runs a form's request while tracking whether it is in flight and why it failed. */
export function useSubmit(send: () => Promise<void>) {
  const [saving, setSaving] = useState(false)
  const [error, setError] = useState<ApiError>()

  async function submit(event: FormEvent) {
    event.preventDefault()
    setSaving(true)
    setError(undefined)
    try {
      await send()
    } catch (cause) {
      setError(cause instanceof ApiError ? cause : new ApiError(0, 'Heartbeat can’t be reached.'))
    } finally {
      setSaving(false)
    }
  }

  const fieldErrors = error?.fieldErrors ?? {}
  const formError = error && Object.keys(fieldErrors).length === 0 ? error.message : undefined
  return { submit, saving, fieldErrors, formError }
}
