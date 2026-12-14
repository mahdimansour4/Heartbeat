package com.heartbeat.monitor;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Clock;
import java.time.Instant;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.TimeUnit;

import com.heartbeat.TestcontainersConfiguration;
import com.heartbeat.monitor.api.DueMonitor;
import com.heartbeat.monitor.api.DueMonitors;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.annotation.Import;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.modulith.test.ApplicationModuleTest;
import org.springframework.modulith.test.ApplicationModuleTest.BootstrapMode;
import org.springframework.test.context.bean.override.convention.TestBean;
import org.springframework.transaction.support.TransactionTemplate;

@ApplicationModuleTest(mode = BootstrapMode.DIRECT_DEPENDENCIES)
@Import(TestcontainersConfiguration.class)
class DueMonitorsIT {

	private static final Instant NOW = Instant.parse("2030-01-01T00:00:00Z");

	private final DueMonitors dueMonitors;

	private final JdbcClient jdbc;

	private final TransactionTemplate transaction;

	@TestBean
	private Clock clock;

	private UUID org;

	@Autowired
	DueMonitorsIT(DueMonitors dueMonitors, JdbcClient jdbc, TransactionTemplate transaction) {
		this.dueMonitors = dueMonitors;
		this.jdbc = jdbc;
		this.transaction = transaction;
	}

	static Clock clock() {
		return Clock.fixed(NOW, ZoneOffset.UTC);
	}

	@BeforeEach
	void startWithoutMonitors() {
		jdbc.sql("DELETE FROM organizations").update();
		org = jdbc.sql("INSERT INTO organizations (name, slug) VALUES ('Org', 'org') RETURNING id")
			.query(UUID.class)
			.single();
	}

	@Test
	void claim_mixedMonitors_returnsOnlyEnabledOnesThatAreDue() {
		UUID due = monitor(NOW, true);
		monitor(NOW.plusSeconds(1), true);
		monitor(NOW, false);

		assertThat(dueMonitors.claim(10)).containsExactly(new DueMonitor(due, NOW, "https://example.com", 5000, 200));
	}

	@Test
	void claim_calledAgain_returnsNothingUntilTheNextInterval() {
		UUID id = monitor(NOW, true);
		dueMonitors.claim(10);

		assertThat(dueMonitors.claim(10)).isEmpty();
		assertThat(nextCheckOf(id)).isEqualTo(NOW.plusSeconds(60));
	}

	@Test
	void claim_afterAnOutage_skipsMissedChecksButKeepsTheRhythm() {
		UUID id = monitor(NOW.minusSeconds(3600 + 35), true);

		assertThat(dueMonitors.claim(10)).hasSize(1);
		assertThat(nextCheckOf(id)).isEqualTo(NOW.plusSeconds(25));
	}

	@Test
	void claim_moreDueThanTheLimit_takesTheLongestWaitingFirst() {
		monitor(NOW.minusSeconds(1), true);
		UUID longestWaiting = monitor(NOW.minusSeconds(9), true);

		assertThat(dueMonitors.claim(1)).extracting(DueMonitor::id).containsExactly(longestWaiting);
	}

	@Test
	void claim_anotherSchedulerIsMidClaim_takesTheRestWithoutWaiting() {
		UUID first = monitor(NOW.minusSeconds(2), true);
		UUID second = monitor(NOW.minusSeconds(1), true);

		transaction.executeWithoutResult(status -> {
			List<DueMonitor> mine = dueMonitors.claim(1);
			List<DueMonitor> theirs = CompletableFuture.supplyAsync(() -> dueMonitors.claim(10))
				.orTimeout(5, TimeUnit.SECONDS)
				.join();

			assertThat(mine).extracting(DueMonitor::id).containsExactly(first);
			assertThat(theirs).extracting(DueMonitor::id).containsExactly(second);
		});
	}

	private UUID monitor(Instant nextCheckAt, boolean enabled) {
		return jdbc.sql("""
				INSERT INTO monitors (org_id, name, type, target, interval_seconds, timeout_ms, expected_status,
				    enabled, next_check_at)
				VALUES (:org, 'Site', 'HTTP', 'https://example.com', 60, 5000, 200, :enabled, :nextCheckAt)
				RETURNING id
				""")
			.param("org", org)
			.param("enabled", enabled)
			.param("nextCheckAt", nextCheckAt.atOffset(ZoneOffset.UTC))
			.query(UUID.class)
			.single();
	}

	private Instant nextCheckOf(UUID id) {
		return jdbc.sql("SELECT next_check_at FROM monitors WHERE id = :id")
			.param("id", id)
			.query(OffsetDateTime.class)
			.single()
			.toInstant();
	}

}
