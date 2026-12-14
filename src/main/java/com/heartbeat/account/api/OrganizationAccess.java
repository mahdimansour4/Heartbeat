package com.heartbeat.account.api;

import java.util.UUID;

import com.heartbeat.shared.error.ForbiddenException;
import com.heartbeat.shared.error.NotFoundException;

/** Answers what a user may do in an organization, without exposing how memberships are stored. */
public interface OrganizationAccess {

	/** @throws NotFoundException if the user is not a member, whether or not the organization exists */
	void requireMember(UUID orgId, UUID userId);

	/**
	 * @throws NotFoundException if the user is not a member, whether or not the organization exists
	 * @throws ForbiddenException if the user is a member but neither an owner nor an admin
	 */
	void requireAdmin(UUID orgId, UUID userId);

}
