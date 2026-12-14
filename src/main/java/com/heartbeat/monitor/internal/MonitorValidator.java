package com.heartbeat.monitor.internal;

import java.net.URI;
import java.net.URISyntaxException;
import java.util.Set;

import com.heartbeat.shared.error.InvalidFieldException;
import com.heartbeat.shared.net.BlockedHostException;
import com.heartbeat.shared.net.PublicHostGuard;

import org.springframework.stereotype.Component;

/** Enforces the rules that annotations on the request cannot express. */
@Component
class MonitorValidator {

	private static final Set<Integer> INTERVALS = Set.of(30, 60, 300);

	private static final int MAX_PORT = 65_535;

	private final PublicHostGuard hostGuard;

	MonitorValidator(PublicHostGuard hostGuard) {
		this.hostGuard = hostGuard;
	}

	/** Resolves the target's host, so it can be as slow as DNS. Do not call it inside a transaction. */
	void validate(MonitorSettings settings) {
		if (!INTERVALS.contains(settings.intervalSeconds())) {
			throw new InvalidFieldException("intervalSeconds", "must be 30, 60 or 300");
		}
		validateTarget(settings.target());
	}

	private void validateTarget(String target) {
		URI uri = parse(target);
		if (!"http".equalsIgnoreCase(uri.getScheme()) && !"https".equalsIgnoreCase(uri.getScheme())) {
			throw invalidTarget("must start with http:// or https://");
		}
		if (uri.getHost() == null || uri.getPort() == 0 || uri.getPort() > MAX_PORT) {
			throw invalidTarget("must be a valid URL");
		}
		if (uri.getUserInfo() != null) {
			throw invalidTarget("must not contain a username or password");
		}
		try {
			hostGuard.resolvePublic(uri.getHost());
		}
		catch (BlockedHostException exception) {
			throw invalidTarget(exception.getMessage());
		}
	}

	private static URI parse(String target) {
		try {
			return new URI(target);
		}
		catch (URISyntaxException exception) {
			throw invalidTarget("must be a valid URL");
		}
	}

	private static InvalidFieldException invalidTarget(String message) {
		return new InvalidFieldException("target", message);
	}

}
