package com.heartbeat.account.internal.org;

import java.io.Serializable;
import java.time.Instant;
import java.util.UUID;

import jakarta.persistence.Embeddable;
import jakarta.persistence.EmbeddedId;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Table;

@Entity
@Table(name = "memberships")
class Membership {

	@EmbeddedId
	private Id id;

	@Enumerated(EnumType.STRING)
	private Role role;

	private Instant createdAt;

	protected Membership() {
	}

	Membership(UUID orgId, UUID userId, Role role, Instant createdAt) {
		this.id = new Id(orgId, userId);
		this.role = role;
		this.createdAt = createdAt;
	}

	Role getRole() {
		return role;
	}

	@Embeddable
	record Id(UUID orgId, UUID userId) implements Serializable {
	}

}
