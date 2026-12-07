package com.jobtracker.security;

/** The authenticated user, taken from a verified JWT. */
public record AuthUser(Long id, String email) {
}
