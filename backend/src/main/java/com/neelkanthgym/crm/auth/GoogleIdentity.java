package com.neelkanthgym.crm.auth;

/** The verified facts we trust from a Google ID token. */
public record GoogleIdentity(String subject, String email, boolean emailVerified, String name) {
}
