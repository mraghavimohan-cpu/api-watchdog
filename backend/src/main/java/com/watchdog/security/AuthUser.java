package com.watchdog.security;

/** The logged-in user, built from the JWT on every request. */
public record AuthUser(Long id, String email) {}