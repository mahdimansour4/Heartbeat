package com.heartbeat.account.internal.org;

import java.time.Instant;
import java.util.UUID;

import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

import org.hibernate.annotations.UuidGenerator;

@Entity
@Table(name = "organizations")
class Organization {

	/** Version 7 ids are time-ordered, so inserts append to the index instead of scattering across it. */
	@Id
	@UuidGenerator(style = UuidGenerator.Style.VERSION_7)
	private UUID id;

	private String name;

	private String slug;

	@Enumerated(EnumType.STRING)
	private Plan plan;

	private Instant createdAt;

	protected Organization() {
	}

	Organization(String name, String slug, Instant createdAt) {
		this.name = name;
		this.slug = slug;
		this.plan = Plan.FREE;
		this.createdAt = createdAt;
	}

	UUID getId() {
		return id;
	}

	String getSlug() {
		return slug;
	}

	Plan getPlan() {
		return plan;
	}

}
