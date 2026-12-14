package com.heartbeat.account.internal.auth;

import java.net.URI;
import java.time.Duration;
import java.util.Base64;

import javax.crypto.SecretKey;
import javax.crypto.spec.SecretKeySpec;

import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * @param jwtSecret Base64-encoded HMAC key of at least 256 bits
 * @param tokenTtl how long a login lasts
 * @param frontendUrl where the browser is sent after logging in, without a trailing slash
 */
@ConfigurationProperties("heartbeat.auth")
record AuthProperties(String jwtSecret, Duration tokenTtl, URI frontendUrl) {

	private static final int MIN_KEY_BYTES = 32;

	AuthProperties {
		if (jwtSecret == null || Base64.getDecoder().decode(jwtSecret).length < MIN_KEY_BYTES) {
			throw new IllegalArgumentException("heartbeat.auth.jwt-secret must be Base64 of at least 32 random bytes");
		}
	}

	SecretKey signingKey() {
		return new SecretKeySpec(Base64.getDecoder().decode(jwtSecret), "HmacSHA256");
	}

	boolean servedOverHttps() {
		return "https".equals(frontendUrl.getScheme());
	}

	/** Leaves out the secret, so logging this record cannot leak it. */
	@Override
	public String toString() {
		return "AuthProperties[tokenTtl=%s, frontendUrl=%s]".formatted(tokenTtl, frontendUrl);
	}

}
