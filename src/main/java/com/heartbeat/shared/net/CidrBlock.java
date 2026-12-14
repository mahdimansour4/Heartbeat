package com.heartbeat.shared.net;

import java.net.InetAddress;

/** An address range such as {@code 10.0.0.0/8}. */
record CidrBlock(byte[] network, int prefixLength) {

	static CidrBlock parse(String cidr) {
		String[] parts = cidr.split("/");
		return new CidrBlock(InetAddress.ofLiteral(parts[0]).getAddress(), Integer.parseInt(parts[1]));
	}

	boolean contains(InetAddress address) {
		byte[] candidate = address.getAddress();
		if (candidate.length != network.length) {
			return false;
		}
		for (int bit = 0; bit < prefixLength; bit++) {
			int mask = 0x80 >> (bit % 8);
			if ((candidate[bit / 8] & mask) != (network[bit / 8] & mask)) {
				return false;
			}
		}
		return true;
	}

}
