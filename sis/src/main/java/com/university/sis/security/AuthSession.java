package com.university.sis.security;

import java.time.Instant;

/** The logged-in user attached to each API request by AuthInterceptor. */
public record AuthSession(String userId, Role role, String name, Instant expiresAt) {

    public enum Role { STUDENT, ADMIN }

    public static final String REQUEST_ATTRIBUTE = "sisSession";

    public boolean isExpired() { return Instant.now().isAfter(expiresAt); }
}
