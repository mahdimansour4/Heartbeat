package com.heartbeat;

import static org.assertj.core.api.Assertions.assertThat;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpRequest.BodyPublishers;
import java.net.http.HttpResponse;
import java.net.http.HttpResponse.BodyHandlers;
import java.util.UUID;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.SpringBootTest.WebEnvironment;
import org.springframework.context.annotation.Import;
import org.springframework.core.env.Environment;
import org.springframework.jdbc.core.simple.JdbcClient;

@Import({ TestcontainersConfiguration.class, RabbitContainerConfiguration.class })
@SpringBootTest(webEnvironment = WebEnvironment.RANDOM_PORT)
class HeartbeatApplicationIT {

	private final JdbcClient jdbc;

	private final Environment environment;

	@Autowired
	HeartbeatApplicationIT(JdbcClient jdbc, Environment environment) {
		this.jdbc = jdbc;
		this.environment = environment;
	}

	@Test
	void migrations_emptyDatabase_generateUuidV7Ids() {
		UUID id = jdbc.sql("INSERT INTO organizations (name, slug) VALUES ('Acme', 'acme') RETURNING id")
			.query(UUID.class)
			.single();

		assertThat(id.version()).isEqualTo(7);
	}

	/** Needs a real server: MockMvc does not perform the error dispatch that used to turn this into a 401. */
	@Test
	void write_withoutCsrfToken_keepsItsForbiddenStatus() throws Exception {
		HttpRequest request = HttpRequest
			.newBuilder(URI.create("http://localhost:" + environment.getProperty("local.server.port") + "/api/v1/orgs"))
			.POST(BodyPublishers.noBody())
			.build();

		try (HttpClient client = HttpClient.newHttpClient()) {
			HttpResponse<Void> response = client.send(request, BodyHandlers.discarding());

			assertThat(response.statusCode()).isEqualTo(403);
		}
	}

}
