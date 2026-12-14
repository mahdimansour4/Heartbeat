package com.heartbeat.checker.internal;

import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Positive;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.validation.annotation.Validated;

/**
 * @param enabled off for instances that leave checking to others
 * @param region names this instance's location; instances sharing a region share its work
 * @param maxConcurrentChecks how many checks this instance runs at once
 */
@Validated
@ConfigurationProperties("heartbeat.checker")
record CheckerProperties(boolean enabled, @Pattern(regexp = "[a-z0-9-]+") String region,
		@Positive int maxConcurrentChecks) {

}
