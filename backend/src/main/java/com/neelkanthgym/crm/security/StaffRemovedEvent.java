package com.neelkanthgym.crm.security;

import java.util.UUID;

/** Published when a staff member is deleted, so other modules can release anything assigned to them. */
public record StaffRemovedEvent(UUID staffId) {
}
