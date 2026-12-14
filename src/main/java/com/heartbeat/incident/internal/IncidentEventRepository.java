package com.heartbeat.incident.internal;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

import org.springframework.data.repository.Repository;

interface IncidentEventRepository extends Repository<IncidentEvent, UUID> {

	IncidentEvent save(IncidentEvent event);

	List<IncidentEvent> findByIncidentIdOrderByOccurredAtAscIdAsc(UUID incidentId);

	Optional<IncidentEvent> findFirstByIncidentIdAndRegionOrderByOccurredAtDescIdDesc(UUID incidentId, String region);

}
