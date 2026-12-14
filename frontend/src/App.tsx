import { useEffect, useState } from 'react'
import { api, ApiError, type User } from './api'
import { ErrorMessage } from './form'
import { IncidentsPage } from './IncidentsPage'
import { Layout } from './Layout'
import { LoginPage } from './LoginPage'
import { MonitorsPage } from './MonitorsPage'
import { OrganizationsPage } from './OrganizationsPage'
import { useRoute } from './useRoute'

type Session = { state: 'loading' } | { state: 'anonymous' } | { state: 'unavailable' } | { state: 'ready'; user: User }

export default function App() {
  const [session, setSession] = useState<Session>({ state: 'loading' })
  const [logoutError, setLogoutError] = useState<string>()
  const route = useRoute()

  useEffect(() => {
    api.me().then(
      (user) => setSession({ state: 'ready', user }),
      (error) =>
        setSession({ state: error instanceof ApiError && error.status === 401 ? 'anonymous' : 'unavailable' }),
    )
  }, [])

  function logOut() {
    setLogoutError(undefined)
    api.logout().then(
      () => setSession({ state: 'anonymous' }),
      (cause: Error) => setLogoutError(cause.message),
    )
  }

  switch (session.state) {
    case 'loading':
      return null
    case 'unavailable':
      return <p className="p-8 text-center text-slate-700">Heartbeat can’t be reached. Try reloading the page.</p>
    case 'anonymous':
      return <LoginPage />
    case 'ready':
      return (
        <Layout user={session.user} onLogOut={logOut}>
          {logoutError && <ErrorMessage>{logoutError}</ErrorMessage>}
          {route.page === 'organizations' && <OrganizationsPage />}
          {route.page === 'monitors' && (
            <MonitorsPage key={route.organizationId} organizationId={route.organizationId} />
          )}
          {route.page === 'incidents' && (
            <IncidentsPage key={route.organizationId} organizationId={route.organizationId} />
          )}
        </Layout>
      )
  }
}
