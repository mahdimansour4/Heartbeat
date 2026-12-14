package com.heartbeat.shared.net;

import java.net.InetAddress;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration(proxyBeanMethods = false)
class NetConfiguration {

	@Bean
	HostResolver hostResolver() {
		return InetAddress::getAllByName;
	}

}
