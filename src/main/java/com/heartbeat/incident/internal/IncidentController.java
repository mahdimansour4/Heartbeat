package com.heartbeat.incident.internal;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

import com.heartbeat.account.api.CurrentUserId;
import com.heartbeat.incident.internal.IncidentService.IncidentWithTimeline;

import org.jspecify.annotations.Nullable;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/orgs/{orgId}/incidents")
class IncidentController {

	private final IncidentService incidents;

	IncidentController(IncidentService incidents) {
		this.incidents = incidents;
	}

	/** The 50 most recent incidents, or with {@code open=true} every unresolved one. */
	@GetMapping
	List<IncidentResponse> list(@PathVariable UUID orgId, @RequestParam(defaultValue = "false") boolean open,
			@CurrentUserId UUID userId) {
		List<Incident> found = open ? incidents.open(orgId, userId) : incidents.recent(orgId, userId);
		return found.stream().map(IncidentResponse::from).toList();
	}

	@GetMapping("/{incidentId}")
	IncidentDetailResponse get(@PathVariable UUID orgId, @PathVariable UUID incidentId, @CurrentUserId UUID userId) {
		IncidentWithTimeline found = incidents.get(orgId, userId, incidentId);
		return new IncidentDetailResponse(IncidentResponse.from(found.incident()),
				found.events().stream().map(EventResponse::from).toList());
	}

	record IncidentResponse(UUID id, UUID monitorId, Instant startedAt, @Nullable Instant resolvedAt, String cause) {

		static IncidentResponse from(Incident incident) {
			return new IncidentResponse(incident.getId(), incident.getMonitorId(), incident.getStartedAt(),
					incident.getResolvedAt().orElse(null), incident.getCause());
		}

	}

	record EventResponse(IncidentEvent.Type type, @Nullable String region, @Nullable String message,
			Instant occurredAt) {

		static EventResponse from(IncidentEvent event) {
			return new EventResponse(event.getType(), event.getRegion().orElse(null), event.getMessage().orElse(null),
					event.getOccurredAt());
		}

	}

	record IncidentDetailResponse(IncidentResponse incident, List<EventResponse> events) {
	}

}
