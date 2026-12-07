package com.zaqsa.hospital.inventory.config;

public final class TenantContext {

    private TenantContext() {
    }

    public static void setTenantId(String tenantId) {
        // Managed centrally by shared TenantContext
    }

    public static String getTenantId() {
        return com.zaqsa.hospital.shared.security.TenantContext.getCurrentTenant();
    }

    public static String requireTenantId() {
        return com.zaqsa.hospital.shared.security.TenantContext.requireTenantId();
    }

    public static Long requireTenantIdLong() {
        String tenantId = requireTenantId();
        try {
            return Long.parseLong(tenantId.trim());
        } catch (NumberFormatException ex) {
            throw new IllegalStateException("Invalid numeric X-Tenant-Id header: " + tenantId, ex);
        }
    }

    public static void clear() {
        // Cleared centrally by JwtAuthenticationFilter
    }
}
