package com.heartbeat.account.internal.user;

import java.util.UUID;

import com.heartbeat.shared.error.NotFoundException;

import org.jspecify.annotations.Nullable;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class UserService {

	private final UserRepository users;

	private final JdbcClient jdbc;

	UserService(UserRepository users, JdbcClient jdbc) {
		this.users = users;
		this.jdbc = jdbc;
	}

	/**
	 * Creates the user on first login and refreshes their email afterwards. A single upsert, because
	 * "find, then insert" would fail when two first logins race each other.
	 */
	@Transactional
	public UUID provisionFromGitHub(long githubId, @Nullable String email) {
		return jdbc.sql("""
				INSERT INTO users (github_id, email) VALUES (:githubId, :email)
				ON CONFLICT (github_id) DO UPDATE SET email = EXCLUDED.email
				RETURNING id
				""").param("githubId", githubId).param("email", email).query(UUID.class).single();
	}

	@Transactional(readOnly = true)
	public User get(UUID userId) {
		return users.findById(userId).orElseThrow(() -> new NotFoundException("User not found"));
	}

}
