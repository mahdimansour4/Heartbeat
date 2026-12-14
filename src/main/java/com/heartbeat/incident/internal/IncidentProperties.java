package com.heartbeat.incident.internal;

import jakarta.validation.constraints.Positive;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.validation.annotation.Validated;

/**
 * @param enabled off for instances that only run checks
 * @param quorum how many regions must agree; keep it above half of them, or they could agree on both up and down
 */
@Validated
@ConfigurationProperties("heartbeat.incident")
record IncidentProperties(boolean enabled, @Positive int quorum) {

}
