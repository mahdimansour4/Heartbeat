import { useEffect, useState } from 'react'

const REFRESH_MS = 5_000

interface Polled<T> {
  data: T | undefined
  error: string | undefined
}

/** Loads data now and every few seconds while the component is shown. Pass a stable function, or it reloads nonstop. */
export function usePolling<T>(load: () => Promise<T>): Polled<T> {
  const [polled, setPolled] = useState<Polled<T>>({ data: undefined, error: undefined })

  useEffect(() => {
    let active = true
    let timer: number | undefined

    async function refresh() {
      try {
        const data = await load()
        if (active) setPolled({ data, error: undefined })
      } catch (cause) {
        // Keep showing what was loaded before, and try again
        if (active) setPolled(({ data }) => ({ data, error: (cause as Error).message }))
      }
      // Scheduled only after the answer, so a slow backend is not flooded with overlapping requests
      if (active) timer = window.setTimeout(refresh, REFRESH_MS)
    }

    void refresh()
    return () => {
      active = false
      window.clearTimeout(timer)
    }
  }, [load])

  return polled
}
