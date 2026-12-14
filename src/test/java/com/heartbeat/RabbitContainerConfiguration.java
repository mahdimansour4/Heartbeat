package com.heartbeat;

import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.springframework.context.annotation.Bean;
import org.testcontainers.rabbitmq.RabbitMQContainer;

/** Separate from the database, so tests without messaging do not wait for a broker. */
@TestConfiguration(proxyBeanMethods = false)
public class RabbitContainerConfiguration {

	/** Keep in sync with docker-compose.yml. */
	@Bean
	@ServiceConnection
	RabbitMQContainer rabbitContainer() {
		return new RabbitMQContainer("rabbitmq:4.4.1-management-alpine");
	}

}
