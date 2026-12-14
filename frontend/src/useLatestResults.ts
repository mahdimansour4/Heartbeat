import { useEffect, useState } from 'react'
import { api, type CheckResult } from './api'

const REFRESH_MS = 5_000

/** The newest result per monitor id, kept up to date while the page is open. */
export function useLatestResults(organizationId: string): Map<string, CheckResult> {
  const [results, setResults] = useState(new Map<string, CheckResult>())

  useEffect(() => {
    let active = true
    let timer: number | undefined

    async function refresh() {
      try {
        const latest = await api.latestResults(organizationId)
        if (active) setResults(new Map(latest.map((result) => [result.monitorId, result])))
      } catch {
        // Keep showing the previous results, which carry their own time, and try again
      }
      // Scheduled only after the answer, so a slow backend is not flooded with overlapping requests
      if (active) timer = window.setTimeout(refresh, REFRESH_MS)
    }

    void refresh()
    return () => {
      active = false
      window.clearTimeout(timer)
    }
  }, [organizationId])

  return results
}
