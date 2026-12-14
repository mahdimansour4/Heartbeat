package com.heartbeat.checker.internal;

import static com.github.tomakehurst.wiremock.client.WireMock.aResponse;
import static com.github.tomakehurst.wiremock.client.WireMock.anyUrl;
import static com.github.tomakehurst.wiremock.client.WireMock.get;
import static com.github.tomakehurst.wiremock.client.WireMock.getRequestedFor;
import static com.github.tomakehurst.wiremock.client.WireMock.ok;
import static com.github.tomakehurst.wiremock.client.WireMock.serverError;
import static com.github.tomakehurst.wiremock.client.WireMock.temporaryRedirect;
import static com.github.tomakehurst.wiremock.client.WireMock.urlEqualTo;
import static org.assertj.core.api.Assertions.assertThat;

import java.io.IOException;
import java.net.InetAddress;
import java.net.ServerSocket;
import java.time.Duration;

import com.github.tomakehurst.wiremock.core.WireMockConfiguration;
import com.github.tomakehurst.wiremock.http.Fault;
import com.github.tomakehurst.wiremock.junit5.WireMockExtension;
import com.heartbeat.shared.net.PublicHostGuard;
import com.heartbeat.shared.net.PublicHostGuards;

import org.apache.hc.client5.http.DnsResolver;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.RegisterExtension;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;

class HttpCheckerTest {

	@RegisterExtension
	static final WireMockExtension SITE = WireMockExtension.newInstance()
		.options(WireMockConfiguration.options().dynamicPort().dynamicHttpsPort())
		.build();

	private final HttpChecker checker = new HttpChecker(LoopbackDnsResolver.INSTANCE);

	@AfterEach
	void close() throws IOException {
		checker.close();
	}

	@Test
	void check_expectedStatus_succeedsWithTiming() {
		SITE.stubFor(get("/health?full=1").willReturn(ok("fine")));

		CheckOutcome outcome = checker.check(url("/health?full=1"), 5000, 200);

		assertThat(outcome.success()).isTrue();
		assertThat(outcome.statusCode()).isEqualTo(200);
		assertThat(outcome.responseTimeMs()).isBetween(0, 5000);
		assertThat(outcome.error()).isNull();
	}

	@Test
	void check_otherStatus_failsButKeepsTheStatus() {
		SITE.stubFor(get(anyUrl()).willReturn(serverError()));

		CheckOutcome outcome = checker.check(url("/"), 5000, 200);

		assertThat(outcome.success()).isFalse();
		assertThat(outcome.statusCode()).isEqualTo(500);
		assertThat(outcome.error()).isEqualTo("Expected status 200 but got 500");
	}

	@Test
	void check_redirect_isReportedNotFollowed() {
		SITE.stubFor(get("/old").willReturn(temporaryRedirect("/new")));

		assertThat(checker.check(url("/old"), 5000, 302).success()).isTrue();
		SITE.verify(0, getRequestedFor(urlEqualTo("/new")));
	}

	@Test
	void check_slowServer_failsAtTheDeadline() {
		SITE.stubFor(get(anyUrl()).willReturn(ok().withFixedDelay(5000)));

		long start = System.nanoTime();
		CheckOutcome outcome = checker.check(url("/"), 1000, 200);

		assertThat(outcome).isEqualTo(CheckOutcome.failed("No response within 1000 ms"));
		assertThat(Duration.ofNanos(System.nanoTime() - start)).isLessThan(Duration.ofMillis(2500));
	}

	/** Only the status matters, so an endless download must neither fail the check nor hold it up. */
	@Test
	void check_bodyThatTakesForever_isNotReadToTheEnd() {
		SITE.stubFor(get(anyUrl()).willReturn(ok("x".repeat(1000)).withChunkedDribbleDelay(100, 20_000)));

		long start = System.nanoTime();
		CheckOutcome outcome = checker.check(url("/"), 10_000, 200);

		assertThat(outcome.success()).isTrue();
		assertThat(Duration.ofNanos(System.nanoTime() - start)).isLessThan(Duration.ofSeconds(4));
	}

	@Test
	void check_untrustedCertificate_fails() {
		String target = "https://site.test:" + SITE.getHttpsPort() + "/";

		assertThat(checker.check(target, 5000, 200)).isEqualTo(CheckOutcome.failed("TLS handshake failed"));
	}

	@ParameterizedTest
	@EnumSource(names = { "CONNECTION_RESET_BY_PEER", "EMPTY_RESPONSE", "RANDOM_DATA_THEN_CLOSE" })
	void check_connectionDropped_failsSayingSo(Fault fault) {
		SITE.stubFor(get(anyUrl()).willReturn(aResponse().withFault(fault)));

		assertThat(checker.check(url("/"), 5000, 200))
			.isEqualTo(CheckOutcome.failed("Connection closed before a response arrived"));
	}

	@Test
	void check_closedPort_fails() throws IOException {
		int closedPort;
		try (ServerSocket socket = new ServerSocket(0)) {
			closedPort = socket.getLocalPort();
		}

		assertThat(checker.check("http://site.test:" + closedPort + "/", 5000, 200))
			.isEqualTo(CheckOutcome.failed("Connection failed"));
	}

	/** Covers names that moved to a private address after saving, and addresses written directly into the URL. */
	@Test
	void check_privateAddress_isNeverContacted() throws IOException {
		PublicHostGuard guard = PublicHostGuards.resolvingEverythingTo(InetAddress.getLoopbackAddress());
		HttpChecker guarded = new HttpChecker(new GuardedDnsResolver(guard));
		try {
			CheckOutcome blocked = CheckOutcome.failed("Host could not be found or is not public");
			assertThat(guarded.check(url("/"), 5000, 200)).isEqualTo(blocked);
			assertThat(guarded.check("http://127.0.0.1:" + SITE.getPort() + "/", 5000, 200)).isEqualTo(blocked);
			assertThat(guarded.check("http://[::1]:" + SITE.getPort() + "/", 5000, 200)).isEqualTo(blocked);
		}
		finally {
			guarded.close();
		}
		assertThat(SITE.getAllServeEvents()).isEmpty();
	}

	private static String url(String path) {
		return "http://site.test:" + SITE.getPort() + path;
	}

	/** Stands in for the guarded resolver, which would rightly refuse to contact a server on this machine. */
	private enum LoopbackDnsResolver implements DnsResolver {

		INSTANCE;

		@Override
		public InetAddress[] resolve(String host) {
			return new InetAddress[] { InetAddress.getLoopbackAddress() };
		}

		@Override
		public String resolveCanonicalHostname(String host) {
			return host;
		}

	}

}
