package com.heartbeat.account.internal.org;

import java.util.UUID;

import com.heartbeat.account.api.OrganizationAccess;
import com.heartbeat.shared.error.ForbiddenException;
import com.heartbeat.shared.error.NotFoundException;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
class MembershipAccess implements OrganizationAccess {

	private final MembershipRepository memberships;

	MembershipAccess(MembershipRepository memberships) {
		this.memberships = memberships;
	}

	@Override
	@Transactional(readOnly = true)
	public void requireMember(UUID orgId, UUID userId) {
		roleOf(orgId, userId);
	}

	@Override
	@Transactional(readOnly = true)
	public void requireAdmin(UUID orgId, UUID userId) {
		if (roleOf(orgId, userId) == Role.MEMBER) {
			throw new ForbiddenException("Only owners and admins can do this");
		}
	}

	private Role roleOf(UUID orgId, UUID userId) {
		return memberships.findById(new Membership.Id(orgId, userId))
			.map(Membership::getRole)
			.orElseThrow(() -> new NotFoundException("Organization not found"));
	}

}
