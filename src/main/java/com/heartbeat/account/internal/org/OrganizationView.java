package com.heartbeat.account.internal.org;

import java.util.UUID;

/** An organization as seen by one of its members. */
record OrganizationView(UUID id, String name, String slug, Plan plan, Role role) {

}
