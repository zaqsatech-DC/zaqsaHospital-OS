package com.zaqsa.hospital.billing.config;

import java.util.UUID;

public final class TenantContext {

    private TenantContext() {
    }

    public static void setTenantId(UUID tenantId) {
        // Managed centrally by shared TenantContext
    }

    public static UUID getTenantId() {
        String raw = com.zaqsa.hospital.shared.security.TenantContext.getCurrentTenant();
        if (raw == null || raw.isBlank()) {
            return null;
        }
        String trimmed = raw.trim();
        return trimmed.matches("\\d+")
                ? new UUID(0L, Long.parseLong(trimmed))
                : UUID.fromString(trimmed);
    }

    public static void setUserRole(String role) {
        // Managed centrally by shared TenantContext
    }

    public static String getUserRole() {
        com.zaqsa.hospital.shared.security.TenantContext ctx =
                com.zaqsa.hospital.shared.security.TenantContext.get();
        return ctx != null && ctx.primaryRole() != null ? ctx.primaryRole() : "";
    }

    public static void clear() {
        // Cleared centrally by JwtAuthenticationFilter
    }
}
