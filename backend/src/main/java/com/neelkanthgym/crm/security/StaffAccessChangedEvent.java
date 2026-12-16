package com.neelkanthgym.crm.security;

import java.util.UUID;

/**
 * Published when a staff member's access changes. Listeners drop cached permissions and, when
 * {@code revokeSessions} is true (deactivated, deleted, login disabled), end their sessions.
 */
public record StaffAccessChangedEvent(UUID staffId, boolean revokeSessions) {
}
