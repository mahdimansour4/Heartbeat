import { useSyncExternalStore } from 'react'

function subscribe(onChange: () => void) {
  window.addEventListener('hashchange', onChange)
  return () => window.removeEventListener('hashchange', onChange)
}

/** Keeps the open organization in the URL (#/orgs/{id}), so reload and the back button work without a router. */
export function useOrganizationId(): string | undefined {
  const hash = useSyncExternalStore(subscribe, () => window.location.hash)
  return hash.match(/^#\/orgs\/([0-9a-z-]+)$/i)?.[1]
}
