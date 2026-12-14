package com.heartbeat.account.internal.org;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

/** Use these queries for reads: they join on the caller's membership, which is the tenant check. */
interface OrganizationRepository extends JpaRepository<Organization, UUID> {

	@Query("""
			SELECT new com.heartbeat.account.internal.org.OrganizationView(o.id, o.name, o.slug, o.plan, m.role)
			FROM Organization o JOIN Membership m ON m.id.orgId = o.id
			WHERE m.id.userId = :userId
			ORDER BY o.name
			""")
	List<OrganizationView> findAllForMember(UUID userId);

	@Query("""
			SELECT new com.heartbeat.account.internal.org.OrganizationView(o.id, o.name, o.slug, o.plan, m.role)
			FROM Organization o JOIN Membership m ON m.id.orgId = o.id
			WHERE o.id = :orgId AND m.id.userId = :userId
			""")
	Optional<OrganizationView> findForMember(UUID orgId, UUID userId);

}
