package com.heartbeat.incident.internal;

import java.time.Instant;
import java.util.Optional;
import java.util.UUID;

import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

import org.hibernate.annotations.UuidGenerator;
import org.jspecify.annotations.Nullable;

/** One entry in an incident's timeline. */
@Entity
@Table(name = "incident_events")
class IncidentEvent {

	enum Type {

		OPENED, REGION_DOWN, REGION_UP, RESOLVED

	}

	@Id
	@UuidGenerator(style = UuidGenerator.Style.VERSION_7)
	private UUID id;

	private UUID incidentId;

	@Enumerated(EnumType.STRING)
	private Type type;

	private String region;

	private String message;

	private Instant occurredAt;

	protected IncidentEvent() {
	}

	private IncidentEvent(UUID incidentId, Type type, @Nullable String region, @Nullable String message,
			Instant occurredAt) {
		this.incidentId = incidentId;
		this.type = type;
		this.region = region;
		this.message = message;
		this.occurredAt = occurredAt;
	}

	static IncidentEvent opened(Incident incident) {
		return new IncidentEvent(incident.getId(), Type.OPENED, null, incident.getCause(), incident.getStartedAt());
	}

	static IncidentEvent regionChanged(Incident incident, RegionState state, Instant at) {
		Type type = state.success() ? Type.REGION_UP : Type.REGION_DOWN;
		return new IncidentEvent(incident.getId(), type, state.region(), state.error(), at);
	}

	static IncidentEvent resolved(Incident incident, String reason, Instant at) {
		return new IncidentEvent(incident.getId(), Type.RESOLVED, null, reason, at);
	}

	Type getType() {
		return type;
	}

	Optional<String> getRegion() {
		return Optional.ofNullable(region);
	}

	Optional<String> getMessage() {
		return Optional.ofNullable(message);
	}

	Instant getOccurredAt() {
		return occurredAt;
	}

}
