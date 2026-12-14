import type { ReactNode } from 'react'
import type { User } from './api'

interface Props {
  user: User
  onLogOut: () => void
  children: ReactNode
}

export function Layout({ user, onLogOut, children }: Props) {
  return (
    <div className="min-h-screen bg-slate-50 text-slate-900">
      <header className="flex items-center justify-between border-b border-slate-200 bg-white px-6 py-3">
        <a href="#/" className="font-semibold">
          Heartbeat
        </a>
        <div className="flex items-center gap-4 text-sm">
          {user.email && <span className="text-slate-600">{user.email}</span>}
          <button type="button" onClick={onLogOut} className="underline">
            Log out
          </button>
        </div>
      </header>
      <main className="mx-auto max-w-3xl p-6">{children}</main>
    </div>
  )
}
