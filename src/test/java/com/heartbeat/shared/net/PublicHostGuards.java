package com.heartbeat.shared.net;

import java.net.InetAddress;

/** Lets tests in other packages build a guard with fake DNS. */
public final class PublicHostGuards {

	private PublicHostGuards() {
	}

	public static PublicHostGuard resolvingEverythingTo(InetAddress address) {
		return new PublicHostGuard(host -> new InetAddress[] { address });
	}

}
