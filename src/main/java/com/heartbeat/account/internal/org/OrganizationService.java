package com.heartbeat.account.internal.org;

import java.time.Clock;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

import com.heartbeat.shared.error.ConflictException;
import com.heartbeat.shared.error.NotFoundException;

import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
class OrganizationService {

	private final OrganizationRepository organizations;

	private final MembershipRepository memberships;

	private final Clock clock;

	OrganizationService(OrganizationRepository organizations, MembershipRepository memberships, Clock clock) {
		this.organizations = organizations;
		this.memberships = memberships;
		this.clock = clock;
	}

	@Transactional
	public OrganizationView create(UUID ownerId, String name, String slug) {
		Instant now = clock.instant();
		Organization organization = insert(new Organization(name, slug, now));
		memberships.save(new Membership(organization.getId(), ownerId, Role.OWNER, now));
		return new OrganizationView(organization.getId(), name, slug, organization.getPlan(), Role.OWNER);
	}

	/** Relies on the unique constraint: checking the slug first would still let two requests race. */
	private Organization insert(Organization organization) {
		try {
			return organizations.saveAndFlush(organization);
		}
		catch (DataIntegrityViolationException exception) {
			throw new ConflictException("Slug '%s' is already taken".formatted(organization.getSlug()), exception);
		}
	}

	@Transactional(readOnly = true)
	public List<OrganizationView> listFor(UUID userId) {
		return organizations.findAllForMember(userId);
	}

	@Transactional(readOnly = true)
	public OrganizationView get(UUID orgId, UUID userId) {
		return organizations.findForMember(orgId, userId)
			.orElseThrow(() -> new NotFoundException("Organization not found"));
	}

}
