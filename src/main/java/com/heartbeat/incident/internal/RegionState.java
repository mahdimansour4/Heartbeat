package com.heartbeat.incident.internal;

import org.jspecify.annotations.Nullable;

/** What one region reported in one round of checks. */
record RegionState(String region, boolean success, @Nullable String error) {

}
