package com.heartbeat.incident.internal;

import java.util.List;
import java.util.UUID;

import com.heartbeat.account.api.OrganizationAccess;
import com.heartbeat.shared.error.NotFoundException;

import org.springframework.data.domain.Limit;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
class IncidentService {

	private static final Limit RECENT = Limit.of(50);

	private final IncidentRepository incidents;

	private final IncidentEventRepository timeline;

	private final OrganizationAccess access;

	record IncidentWithTimeline(Incident incident, List<IncidentEvent> events) {
	}

	IncidentService(IncidentRepository incidents, IncidentEventRepository timeline, OrganizationAccess access) {
		this.incidents = incidents;
		this.timeline = timeline;
		this.access = access;
	}

	@Transactional(readOnly = true)
	public List<Incident> recent(UUID orgId, UUID userId) {
		access.requireMember(orgId, userId);
		return incidents.findByOrgIdOrderByStartedAtDesc(orgId, RECENT);
	}

	@Transactional(readOnly = true)
	public List<Incident> open(UUID orgId, UUID userId) {
		access.requireMember(orgId, userId);
		return incidents.findByOrgIdAndResolvedAtIsNullOrderByStartedAtDesc(orgId);
	}

	@Transactional(readOnly = true)
	public IncidentWithTimeline get(UUID orgId, UUID userId, UUID incidentId) {
		access.requireMember(orgId, userId);
		Incident incident = incidents.findByIdAndOrgId(incidentId, orgId)
			.orElseThrow(() -> new NotFoundException("Incident not found"));
		return new IncidentWithTimeline(incident, timeline.findByIncidentIdOrderByOccurredAtAscIdAsc(incidentId));
	}

}
