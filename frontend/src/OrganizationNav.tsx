interface Props {
  organizationId: string
  current: 'monitors' | 'incidents'
}

export function OrganizationNav({ organizationId, current }: Props) {
  const links = [
    { page: 'monitors', label: 'Monitors', href: `#/orgs/${organizationId}` },
    { page: 'incidents', label: 'Incidents', href: `#/orgs/${organizationId}/incidents` },
  ]
  return (
    <nav className="mb-6 flex gap-4 text-sm">
      <a href="#/" className="underline">
        All organizations
      </a>
      {links.map(({ page, label, href }) => (
        <a
          key={page}
          href={href}
          aria-current={page === current ? 'page' : undefined}
          className={page === current ? 'font-semibold' : 'underline'}
        >
          {label}
        </a>
      ))}
    </nav>
  )
}
