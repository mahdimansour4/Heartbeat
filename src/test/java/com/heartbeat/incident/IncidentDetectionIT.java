package com.heartbeat.incident;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.tuple;

import java.time.Instant;
import java.time.ZoneOffset;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.stream.Stream;

import com.heartbeat.RabbitContainerConfiguration;
import com.heartbeat.TestcontainersConfiguration;
import com.heartbeat.checker.api.CheckCompleted;
import com.heartbeat.incident.api.IncidentOpened;
import com.heartbeat.incident.api.IncidentResolved;
import com.heartbeat.incident.internal.IncidentDetector;
import com.heartbeat.monitor.api.MonitorReconfigured;

import org.assertj.core.groups.Tuple;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.RepeatedTest;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.context.annotation.Import;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.modulith.test.ApplicationModuleTest;
import org.springframework.modulith.test.ApplicationModuleTest.BootstrapMode;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.context.event.ApplicationEvents;
import org.springframework.test.context.event.RecordApplicationEvents;
import org.springframework.transaction.support.TransactionTemplate;

@ApplicationModuleTest(mode = BootstrapMode.DIRECT_DEPENDENCIES)
@Import({ TestcontainersConfiguration.class, RabbitContainerConfiguration.class })
@TestPropertySource(properties = "heartbeat.incident.quorum=2")
@RecordApplicationEvents
class IncidentDetectionIT {

	private static final String EU = "eu-west";

	private static final String US = "us-east";

	private static final String AP = "ap-south";

	private final IncidentDetector detector;

	private final JdbcClient jdbc;

	private final TransactionTemplate transaction;

	private final ApplicationEventPublisher publisher;

	/** Times of consecutive rounds of checks, all after the monitor was created. */
	private final Instant round1 = Instant.now().plusSeconds(60).truncatedTo(ChronoUnit.MILLIS);

	private final Instant round2 = round1.plusSeconds(60);

	private final Instant round3 = round2.plusSeconds(60);

	private UUID monitor;

	@Autowired
	private ApplicationEvents events;

	@Autowired
	IncidentDetectionIT(IncidentDetector detector, JdbcClient jdbc, TransactionTemplate transaction,
			ApplicationEventPublisher publisher) {
		this.detector = detector;
		this.jdbc = jdbc;
		this.transaction = transaction;
		this.publisher = publisher;
	}

	@BeforeEach
	void createMonitor() {
		monitor = jdbc.sql("""
				WITH org AS (INSERT INTO organizations (name, slug) VALUES ('Org', :slug) RETURNING id)
				INSERT INTO monitors (org_id, name, type, target, interval_seconds, timeout_ms, expected_status, enabled)
				SELECT id, 'Site', 'HTTP', 'https://example.com', 60, 5000, 200, true FROM org
				RETURNING id
				""").param("slug", UUID.randomUUID().toString()).query(UUID.class).single();
	}

	@Test
	void oneRegionFailing_opensNothing() {
		down(EU, round1);
		up(US, round1);
		up(AP, round1);

		assertThat(incidents()).isEmpty();
	}

	@Test
	void twoRegionsFailing_openOneIncidentWithItsTimeline() {
		up(AP, round1);
		down(EU, round1);
		down(US, round1);

		assertThat(incidents()).singleElement()
			.satisfies(incident -> assertThat(incident).containsEntry("cause", "Connection failed")
				.containsEntry("resolved_at", null));
		assertThat(timeline()).containsExactly(tuple("OPENED", null), tuple("REGION_DOWN", EU),
				tuple("REGION_DOWN", US));
		assertThat(events.stream(IncidentOpened.class)).singleElement()
			.satisfies(event -> assertThat(event.monitorId()).isEqualTo(monitor))
			.satisfies(event -> assertThat(event.startedAt()).isEqualTo(round1));
	}

	@Test
	void regionsFailingInDifferentRounds_openNothing() {
		down(EU, round1);
		up(EU, round2);
		down(US, round2);
		up(AP, round2);
		down(AP, round3);

		assertThat(incidents()).isEmpty();
	}

	@Test
	void outageContinues_keepsOneIncidentAndNotesOnlyChanges() {
		down(EU, round1);
		down(US, round1);
		down(EU, round2);
		down(US, round2);
		down(AP, round2);

		assertThat(incidents()).hasSize(1);
		assertThat(timeline()).containsExactly(tuple("OPENED", null), tuple("REGION_DOWN", EU),
				tuple("REGION_DOWN", US), tuple("REGION_DOWN", AP));
	}

	@Test
	void quorumRecovers_resolvesTheIncident() {
		down(EU, round1);
		down(US, round1);
		up(EU, round2);
		assertThat(openIncidents()).hasSize(1);

		up(US, round2);

		assertThat(openIncidents()).isEmpty();
		assertThat(timeline()).endsWith(tuple("REGION_UP", EU), tuple("REGION_UP", US), tuple("RESOLVED", null));
		assertThat(events.stream(IncidentResolved.class)).singleElement()
			.satisfies(event -> assertThat(event.reason()).isEqualTo("Up again in eu-west, us-east"))
			.satisfies(event -> assertThat(event.resolvedAt()).isEqualTo(round2));
	}

	@Test
	void downAgainAfterRecovery_opensASecondIncident() {
		down(EU, round1);
		down(US, round1);
		up(EU, round2);
		up(US, round2);
		down(EU, round3);
		down(US, round3);

		assertThat(incidents()).hasSize(2);
		assertThat(openIncidents()).hasSize(1);
	}

	@Test
	void repeatedAndLateResults_changeNothing() {
		up(EU, round2);
		up(US, round2);
		down(EU, round1);
		down(US, round1);
		assertThat(incidents()).isEmpty();

		down(EU, round3);
		down(EU, round3);
		assertThat(incidents()).isEmpty();
	}

	/** Without the lock, transactions do not see each other's reports and no quorum is ever seen. */
	@RepeatedTest(10)
	void allRegionsReportAtOnce_openExactlyOneIncident() {
		CompletableFuture<?>[] reports = Stream.of(EU, US, AP)
			.map(region -> CompletableFuture.runAsync(() -> down(region, round1),
					task -> Thread.ofVirtual().start(task)))
			.toArray(CompletableFuture[]::new);
		CompletableFuture.allOf(reports).join();

		assertThat(incidents()).hasSize(1);
		assertThat(timeline()).filteredOn(entry -> entry.toList().getFirst().equals("REGION_DOWN")).hasSize(3);
	}

	@Test
	void monitorPaused_resolvesTheIncidentWithTheReason() {
		down(EU, round1);
		down(US, round1);

		reconfigured(false);

		assertThat(openIncidents()).isEmpty();
		assertThat(events.stream(IncidentResolved.class)).extracting(IncidentResolved::reason)
			.containsExactly("Monitor was paused");
	}

	@Test
	void resultsFromBeforeASettingsChange_areIgnored() {
		jdbc.sql("UPDATE monitors SET settings_changed_at = :at WHERE id = :id")
			.param("at", round2.atOffset(ZoneOffset.UTC))
			.param("id", monitor)
			.update();

		down(EU, round1);
		down(US, round1);
		assertThat(incidents()).isEmpty();

		down(EU, round2);
		down(US, round2);
		assertThat(incidents()).hasSize(1);
	}

	@Test
	void resultOfADeletedMonitor_isIgnored() {
		jdbc.sql("DELETE FROM monitors WHERE id = :id").param("id", monitor).update();

		down(EU, round1);
		down(US, round1);

		assertThat(incidents()).isEmpty();
	}

	private void up(String region, Instant round) {
		detector.process(new CheckCompleted(monitor, round, region, true, 200, 20, null));
	}

	private void down(String region, Instant round) {
		detector.process(new CheckCompleted(monitor, round, region, false, null, null, "Connection failed"));
	}

	private void reconfigured(boolean enabled) {
		transaction
			.executeWithoutResult(status -> publisher.publishEvent(new MonitorReconfigured(monitor, enabled)));
	}

	private List<Map<String, Object>> incidents() {
		return jdbc.sql("SELECT * FROM incidents WHERE monitor_id = :id").param("id", monitor).query().listOfRows();
	}

	private List<Map<String, Object>> openIncidents() {
		return incidents().stream().filter(incident -> incident.get("resolved_at") == null).toList();
	}

	private List<Tuple> timeline() {
		return jdbc.sql("""
				SELECT e.type, e.region FROM incident_events e JOIN incidents i ON i.id = e.incident_id
				WHERE i.monitor_id = :id ORDER BY e.occurred_at, e.id
				""")
			.param("id", monitor)
			.query((row, index) -> tuple(row.getString("type"), row.getString("region")))
			.list();
	}

}
