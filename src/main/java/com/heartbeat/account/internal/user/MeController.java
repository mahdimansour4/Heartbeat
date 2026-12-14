package com.heartbeat.account.internal.user;

import java.util.UUID;

import com.heartbeat.account.api.CurrentUserId;

import org.jspecify.annotations.Nullable;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
class MeController {

	private final UserService users;

	MeController(UserService users) {
		this.users = users;
	}

	@GetMapping("/api/v1/me")
	MeResponse me(@CurrentUserId UUID userId) {
		User user = users.get(userId);
		return new MeResponse(user.getId(), user.getEmail().orElse(null));
	}

	record MeResponse(UUID id, @Nullable String email) {
	}

}
