import { useEffect, useState } from 'react'
import { api, ApiError, type User } from './api'
import { LoginPage } from './LoginPage'
import { OrganizationsPage } from './OrganizationsPage'

type Session = { state: 'loading' } | { state: 'anonymous' } | { state: 'unavailable' } | { state: 'ready'; user: User }

export default function App() {
  const [session, setSession] = useState<Session>({ state: 'loading' })

  useEffect(() => {
    api.me().then(
      (user) => setSession({ state: 'ready', user }),
      (error) =>
        setSession({ state: error instanceof ApiError && error.status === 401 ? 'anonymous' : 'unavailable' }),
    )
  }, [])

  switch (session.state) {
    case 'loading':
      return null
    case 'unavailable':
      return <p className="p-8 text-center text-slate-700">Heartbeat can’t be reached. Try reloading the page.</p>
    case 'anonymous':
      return <LoginPage />
    case 'ready':
      return <OrganizationsPage user={session.user} onLoggedOut={() => setSession({ state: 'anonymous' })} />
  }
}
