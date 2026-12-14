import { useEffect, useState, type FormEvent } from 'react'
import { api, ApiError, type Organization, type User } from './api'

interface Props {
  user: User
  onLoggedOut: () => void
}

export function OrganizationsPage({ user, onLoggedOut }: Props) {
  const [organizations, setOrganizations] = useState<Organization[]>()
  const [error, setError] = useState<string>()

  useEffect(() => {
    api.organizations().then(setOrganizations, (cause: Error) => setError(cause.message))
  }, [])

  function logOut() {
    api.logout().then(onLoggedOut, (cause: Error) => setError(cause.message))
  }

  return (
    <div className="min-h-screen bg-slate-50 text-slate-900">
      <header className="flex items-center justify-between border-b border-slate-200 bg-white px-6 py-3">
        <span className="font-semibold">Heartbeat</span>
        <div className="flex items-center gap-4 text-sm">
          {user.email && <span className="text-slate-600">{user.email}</span>}
          <button type="button" onClick={logOut} className="underline">
            Log out
          </button>
        </div>
      </header>
      <main className="mx-auto max-w-2xl p-6">
        <h1 className="text-xl font-semibold">Organizations</h1>
        {error && (
          <p role="alert" className="mt-4 text-red-700">
            {error}
          </p>
        )}
        {organizations?.length === 0 && (
          <p className="mt-4 text-slate-600">You have no organizations yet. Create one to get started.</p>
        )}
        <ul className="mt-4 space-y-2">
          {organizations?.map((organization) => (
            <li
              key={organization.id}
              className="flex justify-between rounded-md border border-slate-200 bg-white px-4 py-3"
            >
              <span>
                {organization.name} <span className="text-slate-500">/{organization.slug}</span>
              </span>
              <span className="text-sm text-slate-500">{organization.role.toLowerCase()}</span>
            </li>
          ))}
        </ul>
        <CreateOrganizationForm
          onCreated={(created) => setOrganizations((current) => [...(current ?? []), created])}
        />
      </main>
    </div>
  )
}

function CreateOrganizationForm({ onCreated }: { onCreated: (organization: Organization) => void }) {
  const [name, setName] = useState('')
  const [slug, setSlug] = useState('')
  const [error, setError] = useState<ApiError>()
  const [saving, setSaving] = useState(false)

  async function submit(event: FormEvent) {
    event.preventDefault()
    setSaving(true)
    setError(undefined)
    try {
      onCreated(await api.createOrganization(name, slug))
      setName('')
      setSlug('')
    } catch (cause) {
      setError(cause instanceof ApiError ? cause : new ApiError(0, 'Heartbeat can’t be reached.'))
    } finally {
      setSaving(false)
    }
  }

  const hasFieldErrors = error && Object.keys(error.fieldErrors).length > 0

  return (
    <form onSubmit={submit} className="mt-8 space-y-4 rounded-md border border-slate-200 bg-white p-4">
      <h2 className="font-medium">New organization</h2>
      <Field label="Name" value={name} onChange={setName} error={error?.fieldErrors.name} />
      <Field
        label="Slug"
        hint="Lowercase letters, digits and hyphens"
        value={slug}
        onChange={setSlug}
        error={error?.fieldErrors.slug}
      />
      {error && !hasFieldErrors && (
        <p role="alert" className="text-sm text-red-700">
          {error.message}
        </p>
      )}
      <button
        type="submit"
        disabled={saving}
        className="rounded-md bg-slate-900 px-4 py-2 text-sm font-medium text-white hover:bg-slate-700 disabled:opacity-50"
      >
        Create organization
      </button>
    </form>
  )
}

interface FieldProps {
  label: string
  hint?: string
  value: string
  onChange: (value: string) => void
  error?: string
}

function Field({ label, hint, value, onChange, error }: FieldProps) {
  return (
    <label className="block text-sm">
      <span className="font-medium">{label}</span>
      {hint && <span className="ml-2 text-slate-500">{hint}</span>}
      <input
        required
        value={value}
        onChange={(event) => onChange(event.target.value)}
        aria-invalid={error !== undefined}
        className="mt-1 block w-full rounded-md border border-slate-300 px-3 py-2"
      />
      {error && <span className="mt-1 block text-red-700">{error}</span>}
    </label>
  )
}
