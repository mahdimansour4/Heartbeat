import { useEffect, useState } from 'react'
import { api, type Organization } from './api'
import { ErrorMessage, Field, primaryButtonClass } from './form'
import { useSubmit } from './useSubmit'

export function OrganizationsPage() {
  const [organizations, setOrganizations] = useState<Organization[]>()
  const [error, setError] = useState<string>()

  useEffect(() => {
    api.organizations().then(setOrganizations, (cause: Error) => setError(cause.message))
  }, [])

  return (
    <>
      <h1 className="text-xl font-semibold">Organizations</h1>
      {error && <ErrorMessage>{error}</ErrorMessage>}
      {organizations?.length === 0 && (
        <p className="mt-4 text-slate-600">You have no organizations yet. Create one to get started.</p>
      )}
      <ul className="mt-4 space-y-2">
        {organizations?.map((organization) => (
          <li key={organization.id}>
            <a
              href={`#/orgs/${organization.id}`}
              className="flex justify-between rounded-md border border-slate-200 bg-white px-4 py-3 hover:border-slate-400"
            >
              <span>
                {organization.name} <span className="text-slate-500">/{organization.slug}</span>
              </span>
              <span className="text-sm text-slate-500">{organization.role.toLowerCase()}</span>
            </a>
          </li>
        ))}
      </ul>
      <CreateOrganizationForm onCreated={(created) => setOrganizations((current) => [...(current ?? []), created])} />
    </>
  )
}

function CreateOrganizationForm({ onCreated }: { onCreated: (organization: Organization) => void }) {
  const [name, setName] = useState('')
  const [slug, setSlug] = useState('')
  const { submit, saving, fieldErrors, formError } = useSubmit(async () => {
    onCreated(await api.createOrganization(name, slug))
    setName('')
    setSlug('')
  })

  return (
    <form onSubmit={submit} className="mt-8 space-y-4 rounded-md border border-slate-200 bg-white p-4">
      <h2 className="font-medium">New organization</h2>
      <Field label="Name" value={name} onChange={setName} error={fieldErrors.name} />
      <Field
        label="Slug"
        hint="Lowercase letters, digits and hyphens"
        value={slug}
        onChange={setSlug}
        error={fieldErrors.slug}
      />
      {formError && <ErrorMessage>{formError}</ErrorMessage>}
      <button type="submit" disabled={saving} className={primaryButtonClass}>
        Create organization
      </button>
    </form>
  )
}
