package com.heartbeat.account.internal.user;

import java.util.UUID;

import org.jspecify.annotations.Nullable;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
class MeController {

	private final UserService users;

	MeController(UserService users) {
		this.users = users;
	}

	@GetMapping("/api/v1/me")
	MeResponse me(@AuthenticationPrincipal Jwt jwt) {
		User user = users.get(UUID.fromString(jwt.getSubject()));
		return new MeResponse(user.getId(), user.getEmail().orElse(null));
	}

	record MeResponse(UUID id, @Nullable String email) {
	}

}
