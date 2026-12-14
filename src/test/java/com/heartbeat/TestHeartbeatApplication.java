package com.heartbeat;

import org.springframework.boot.SpringApplication;

public class TestHeartbeatApplication {

	public static void main(String[] args) {
		SpringApplication.from(HeartbeatApplication::main).with(TestcontainersConfiguration.class, RabbitContainerConfiguration.class).run(args);
	}

}
