package com.heartbeat.checker.internal;

import java.io.IOException;
import java.net.ConnectException;
import java.net.SocketException;
import java.net.URI;
import java.net.UnknownHostException;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;

import javax.net.ssl.SSLException;

import jakarta.annotation.PreDestroy;

import org.apache.hc.client5.http.DnsResolver;
import org.apache.hc.client5.http.classic.methods.HttpGet;
import org.apache.hc.client5.http.impl.classic.CloseableHttpClient;
import org.apache.hc.client5.http.impl.classic.HttpClients;
import org.apache.hc.client5.http.impl.io.ManagedHttpClientConnectionFactory;
import org.apache.hc.client5.http.impl.io.PoolingHttpClientConnectionManagerBuilder;
import org.apache.hc.client5.http.routing.RoutingSupport;
import org.apache.hc.core5.http.ClassicHttpResponse;
import org.apache.hc.core5.http.HttpException;
import org.apache.hc.core5.http.NoHttpResponseException;
import org.apache.hc.core5.http.config.Http1Config;
import org.apache.hc.core5.io.Closer;
import org.springframework.stereotype.Component;

@Component
class HttpChecker {

	/** Effectively unlimited: the number of checks in flight is already capped by {@link CheckRequestListener}. */
	private static final int MAX_CONNECTIONS = 100_000;

	private final CloseableHttpClient client;

	private final ExecutorService requests = Executors.newVirtualThreadPerTaskExecutor();

	HttpChecker(DnsResolver dnsResolver) {
		this.client = createClient(dnsResolver);
	}

	/**
	 * Runs the request on its own virtual thread to enforce one deadline over everything: DNS, connecting, TLS and
	 * waiting. Client timeouts apply per phase or per read, so a server that trickles bytes could outlast them all.
	 */
	CheckOutcome check(String target, int timeoutMs, int expectedStatus) {
		Future<CheckOutcome> request = requests.submit(() -> send(URI.create(target), expectedStatus));
		try {
			return request.get(timeoutMs, TimeUnit.MILLISECONDS);
		}
		catch (TimeoutException exception) {
			return CheckOutcome.failed("No response within %d ms".formatted(timeoutMs));
		}
		catch (ExecutionException exception) {
			return CheckOutcome.failed(describe(exception.getCause()));
		}
		catch (InterruptedException exception) {
			Thread.currentThread().interrupt();
			throw new IllegalStateException("Interrupted while checking", exception);
		}
		finally {
			// Interrupting a virtual thread closes the socket it is blocked on
			request.cancel(true);
		}
	}

	private CheckOutcome send(URI target, int expectedStatus) throws IOException, HttpException {
		long start = System.nanoTime();
		HttpGet request = new HttpGet(target);
		ClassicHttpResponse response = client.executeOpen(RoutingSupport.determineHost(request), request, null);
		try {
			int elapsedMs = (int) TimeUnit.NANOSECONDS.toMillis(System.nanoTime() - start);
			return CheckOutcome.responded(expectedStatus, response.getCode(), elapsedMs);
		}
		finally {
			// Drop the connection first: closing the response alone would read the rest of the body, however long
			request.cancel();
			Closer.closeQuietly(response);
		}
	}

	/** Fixed texts only. Exception messages can contain internal addresses, and users see these. */
	private static String describe(Throwable cause) {
		return switch (cause) {
			case UnknownHostException _ -> "Host could not be found or is not public";
			case SSLException _ -> "TLS handshake failed";
			case ConnectException _ -> "Connection failed";
			case SocketException _, NoHttpResponseException _ -> "Connection closed before a response arrived";
			default -> "No valid HTTP response";
		};
	}

	/** Every check gets a fresh connection, so each one exercises DNS, TLS and the address guard again. */
	private static CloseableHttpClient createClient(DnsResolver dnsResolver) {
		Http1Config limits = Http1Config.custom().setMaxLineLength(16_384).setMaxHeaderCount(200).build();
		return HttpClients.custom()
			.setConnectionManager(PoolingHttpClientConnectionManagerBuilder.create()
				.setDnsResolver(dnsResolver)
				.setConnectionFactory(ManagedHttpClientConnectionFactory.builder().http1Config(limits).build())
				.setMaxConnTotal(MAX_CONNECTIONS)
				.setMaxConnPerRoute(MAX_CONNECTIONS)
				.build())
			.setConnectionReuseStrategy((request, response, context) -> false)
			.setUserAgent("Heartbeat")
			.disableRedirectHandling()
			.disableAutomaticRetries()
			.disableCookieManagement()
			.disableAuthCaching()
			.disableContentCompression()
			.build();
	}

	@PreDestroy
	void close() throws IOException {
		requests.shutdownNow();
		client.close();
	}

}
