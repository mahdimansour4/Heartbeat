package com.heartbeat.shared.net;

import java.net.InetAddress;
import java.net.UnknownHostException;

/** A seam over DNS, so tests decide what a name resolves to. */
@FunctionalInterface
public interface HostResolver {

	InetAddress[] resolve(String host) throws UnknownHostException;

}
