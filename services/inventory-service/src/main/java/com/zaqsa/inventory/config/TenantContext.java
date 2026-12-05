package com.zaqsa.inventory.config;

public final class TenantContext {

    private static final ThreadLocal<String> CURRENT_TENANT = new ThreadLocal<>();

    private TenantContext() {
    }

    public static void setTenantId(String tenantId) {
        CURRENT_TENANT.set(tenantId);
    }

    public static String getTenantId() {
        return CURRENT_TENANT.get();
    }

    public static String requireTenantId() {
        String tenantId = CURRENT_TENANT.get();
        if (tenantId == null || tenantId.isBlank()) {
            throw new IllegalStateException("Tenant ID is not set in the current context");
        }
        return tenantId;
    }

    public static Long requireTenantIdLong() {
        String tenantId = requireTenantId();
        try {
            return Long.parseLong(tenantId);
        } catch (NumberFormatException ex) {
            throw new IllegalStateException("Invalid numeric X-Tenant-Id header: " + tenantId, ex);
        }
    }

    public static void clear() {
        CURRENT_TENANT.remove();
    }
}
