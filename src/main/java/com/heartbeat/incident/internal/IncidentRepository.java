package com.heartbeat.incident.internal;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

import org.springframework.data.domain.Limit;
import org.springframework.data.repository.Repository;

interface IncidentRepository extends Repository<Incident, UUID> {

	Incident save(Incident incident);

	Optional<Incident> findByMonitorIdAndResolvedAtIsNull(UUID monitorId);

	Optional<Incident> findByIdAndOrgId(UUID id, UUID orgId);

	List<Incident> findByOrgIdOrderByStartedAtDesc(UUID orgId, Limit limit);

	List<Incident> findByOrgIdAndResolvedAtIsNullOrderByStartedAtDesc(UUID orgId);

}
