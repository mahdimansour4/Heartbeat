package com.heartbeat;

import static com.github.tomakehurst.wiremock.client.WireMock.get;
import static com.github.tomakehurst.wiremock.client.WireMock.ok;
import static com.github.tomakehurst.wiremock.client.WireMock.serviceUnavailable;
import static org.assertj.core.api.Assertions.assertThat;
import static org.awaitility.Awaitility.await;

import java.net.InetAddress;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import com.github.tomakehurst.wiremock.core.WireMockConfiguration;
import com.github.tomakehurst.wiremock.junit5.WireMockExtension;
import com.heartbeat.checker.api.CheckCompleted;

import org.apache.hc.client5.http.DnsResolver;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.RegisterExtension;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.test.context.bean.override.convention.TestBean;

/** Follows checks through every module: scheduler, RabbitMQ, checker, RabbitMQ again, TimescaleDB and incidents. */
@SpringBootTest(properties = "heartbeat.scheduler.enabled=true")
@Import({ TestcontainersConfiguration.class, RabbitContainerConfiguration.class })
class CheckFlowIT {

	private static final Duration PATIENCE = Duration.ofSeconds(20);

	@RegisterExtension
	static final WireMockExtension SITE = WireMockExtension.newInstance()
		.options(WireMockConfiguration.options().dynamicPort())
		.build();

	private final JdbcClient jdbc;

	private final RabbitTemplate rabbit;

	/** The real one would rightly refuse to contact a server on this machine. */
	@TestBean
	private DnsResolver dnsResolver;

	@Autowired
	CheckFlowIT(JdbcClient jdbc, RabbitTemplate rabbit) {
		this.jdbc = jdbc;
		this.rabbit = rabbit;
	}

	static DnsResolver dnsResolver() {
		return new DnsResolver() {

			@Override
			public InetAddress[] resolve(String host) {
				return new InetAddress[] { InetAddress.getLoopbackAddress() };
			}

			@Override
			public String resolveCanonicalHostname(String host) {
				return host;
			}

		};
	}

	@Test
	void dueMonitors_areCheckedAndTheirResultsStored() {
		SITE.stubFor(get("/up").willReturn(ok()));
		SITE.stubFor(get("/down").willReturn(serviceUnavailable()));
		UUID up = dueMonitor("/up");
		UUID down = dueMonitor("/down");

		await().atMost(PATIENCE).untilAsserted(() -> {
			assertThat(resultsOf(up)).singleElement()
				.satisfies(result -> assertThat(result).containsEntry("success", true)
					.containsEntry("region", "local")
					.containsEntry("status_code", 200));
			assertThat(resultsOf(down)).singleElement()
				.satisfies(result -> assertThat(result).containsEntry("success", false)
					.containsEntry("error", "Expected status 200 but got 503"));
		});
	}

	@Test
	void failingMonitor_opensAnIncident() {
		SITE.stubFor(get("/broken").willReturn(serviceUnavailable()));
		UUID broken = dueMonitor("/broken");

		await().atMost(PATIENCE)
			.untilAsserted(() -> assertThat(jdbc.sql("SELECT cause FROM incidents WHERE monitor_id = :id")
				.param("id", broken)
				.query(String.class)
				.list()).containsExactly("Expected status 200 but got 503"));
	}

	@Test
	void resultDeliveredTwice_isStoredOnce() {
		UUID monitor = UUID.randomUUID();
		UUID marker = UUID.randomUUID();
		Instant time = Instant.parse("2030-01-01T00:00:00Z");
		publish(new CheckCompleted(monitor, time, "local", true, 200, 12, null));
		publish(new CheckCompleted(monitor, time, "local", true, 200, 12, null));
		publish(new CheckCompleted(marker, time, "local", true, 200, 12, null));

		// Results are stored in order, so once the marker is there the duplicate has been dealt with
		await().atMost(PATIENCE).until(() -> resultsOf(marker).size() == 1);
		assertThat(resultsOf(monitor)).hasSize(1);
	}

	private void publish(CheckCompleted result) {
		rabbit.convertAndSend(CheckCompleted.EXCHANGE, "", result);
	}

	private List<Map<String, Object>> resultsOf(UUID monitorId) {
		return jdbc.sql("SELECT * FROM check_results WHERE monitor_id = :id").param("id", monitorId).query().listOfRows();
	}

	private UUID dueMonitor(String path) {
		return jdbc.sql("""
				WITH org AS (INSERT INTO organizations (name, slug) VALUES ('Org', :slug) RETURNING id)
				INSERT INTO monitors (org_id, name, type, target, interval_seconds, timeout_ms, expected_status, enabled)
				SELECT id, 'Site', 'HTTP', :target, 300, 5000, 200, true FROM org
				RETURNING id
				""")
			.param("slug", UUID.randomUUID().toString())
			.param("target", "http://site.test:" + SITE.getPort() + path)
			.query(UUID.class)
			.single();
	}

}
