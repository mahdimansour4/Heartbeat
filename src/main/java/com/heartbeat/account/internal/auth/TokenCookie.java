package com.heartbeat.account.internal.auth;

import java.time.Duration;

import jakarta.servlet.http.Cookie;
import jakarta.servlet.http.HttpServletRequest;

import org.jspecify.annotations.Nullable;
import org.springframework.http.ResponseCookie;
import org.springframework.security.oauth2.server.resource.web.BearerTokenResolver;
import org.springframework.stereotype.Component;
import org.springframework.web.util.WebUtils;

/** Carries the login token in an HttpOnly cookie, out of reach of injected scripts (unlike localStorage). */
@Component
class TokenCookie implements BearerTokenResolver {

	static final String NAME = "heartbeat_token";

	private final AuthProperties properties;

	TokenCookie(AuthProperties properties) {
		this.properties = properties;
	}

	ResponseCookie holding(String token) {
		return build(token, properties.tokenTtl());
	}

	ResponseCookie expired() {
		return build("", Duration.ZERO);
	}

	@Override
	public @Nullable String resolve(HttpServletRequest request) {
		Cookie cookie = WebUtils.getCookie(request, NAME);
		return cookie == null || cookie.getValue().isEmpty() ? null : cookie.getValue();
	}

	private ResponseCookie build(String value, Duration maxAge) {
		return ResponseCookie.from(NAME, value)
			.httpOnly(true)
			.secure(properties.servedOverHttps())
			.sameSite("Lax")
			.path("/")
			.maxAge(maxAge)
			.build();
	}

}
