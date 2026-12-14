package com.heartbeat.monitor.internal;

import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.Repository;

/** Extends the bare {@link Repository} on purpose: there is no inherited findById that would skip the tenant filter. */
interface MonitorRepository extends Repository<Monitor, UUID> {

	Monitor save(Monitor monitor);

	List<Monitor> findAllByOrgIdOrderByName(UUID orgId);

	@Query("SELECT m.id FROM Monitor m WHERE m.orgId = :orgId")
	Set<UUID> findIdsByOrgId(UUID orgId);

	Optional<Monitor> findByIdAndOrgId(UUID id, UUID orgId);

	long deleteByIdAndOrgId(UUID id, UUID orgId);

}
