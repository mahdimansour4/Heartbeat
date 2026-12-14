package com.heartbeat.account.internal.user;

import java.time.Instant;
import java.util.Optional;
import java.util.UUID;

import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

@Entity
@Table(name = "users")
public class User {

	@Id
	private UUID id;

	private long githubId;

	private String email;

	private Instant createdAt;

	protected User() {
	}

	public UUID getId() {
		return id;
	}

	public Optional<String> getEmail() {
		return Optional.ofNullable(email);
	}

}
