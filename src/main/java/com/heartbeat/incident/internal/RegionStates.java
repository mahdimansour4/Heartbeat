package com.heartbeat.incident.internal;

import java.time.Instant;
import java.time.ZoneOffset;
import java.util.List;
import java.util.UUID;

import com.heartbeat.checker.api.CheckCompleted;

import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

/** The latest report of each region. Plain SQL, because it is written for every single check result. */
@Repository
class RegionStates {

	private final JdbcClient jdbc;

	RegionStates(JdbcClient jdbc) {
		this.jdbc = jdbc;
	}

	/**
	 * Serializes everything that can change a monitor's incidents, until the transaction ends. Without it, two regions
	 * reporting at the same moment would each miss the other's uncommitted report, and neither would see a quorum.
	 */
	void lock(UUID monitorId) {
		jdbc.sql("SELECT pg_advisory_xact_lock(hashtextextended(:id, 0))")
			.param("id", monitorId.toString())
			.query(row -> {
			});
	}

	/** @return false if the region already reported this or a newer check, so the result changes nothing */
	boolean record(CheckCompleted result) {
		return jdbc.sql("""
				INSERT INTO monitor_region_states AS s (monitor_id, region, checked_at, success, error)
				VALUES (:monitorId, :region, :checkedAt, :success, :error)
				ON CONFLICT (monitor_id, region) DO UPDATE
				SET checked_at = EXCLUDED.checked_at, success = EXCLUDED.success, error = EXCLUDED.error
				WHERE s.checked_at < EXCLUDED.checked_at
				""")
			.param("monitorId", result.monitorId())
			.param("region", result.region())
			.param("checkedAt", result.scheduledAt().atOffset(ZoneOffset.UTC))
			.param("success", result.success())
			.param("error", result.error())
			.update() == 1;
	}

	List<RegionState> inRound(UUID monitorId, Instant scheduledAt) {
		return jdbc.sql("""
				SELECT region, success, error FROM monitor_region_states
				WHERE monitor_id = :monitorId AND checked_at = :checkedAt
				ORDER BY region
				""")
			.param("monitorId", monitorId)
			.param("checkedAt", scheduledAt.atOffset(ZoneOffset.UTC))
			.query(RegionState.class)
			.list();
	}

	void forget(UUID monitorId) {
		jdbc.sql("DELETE FROM monitor_region_states WHERE monitor_id = :id").param("id", monitorId).update();
	}

}
