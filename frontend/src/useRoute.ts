import { useSyncExternalStore } from 'react'

function subscribe(onChange: () => void) {
  window.addEventListener('hashchange', onChange)
  return () => window.removeEventListener('hashchange', onChange)
}

export type Route = { page: 'organizations' } | { page: 'monitors' | 'incidents'; organizationId: string }

/** Keeps the open page in the URL (#/orgs/{id}/incidents), so reload and the back button work without a router. */
export function useRoute(): Route {
  const hash = useSyncExternalStore(subscribe, () => window.location.hash)
  const match = hash.match(/^#\/orgs\/([0-9a-z-]+)(\/incidents)?$/i)
  if (!match) return { page: 'organizations' }
  return { page: match[2] ? 'incidents' : 'monitors', organizationId: match[1] }
}
