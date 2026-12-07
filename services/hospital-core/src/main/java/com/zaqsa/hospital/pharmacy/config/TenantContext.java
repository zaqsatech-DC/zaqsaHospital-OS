package com.zaqsa.hospital.pharmacy.config;

public final class TenantContext {

    private TenantContext() {
    }

    public static void setTenantId(Long tenantId) {
        // Managed centrally by shared TenantContext
    }

    public static Long getTenantId() {
        String tid = com.zaqsa.hospital.shared.security.TenantContext.getCurrentTenant();
        if (tid == null || tid.isBlank()) {
            return null;
        }
        try {
            return Long.parseLong(tid.trim());
        } catch (NumberFormatException ex) {
            return null;
        }
    }

    public static void setUserId(Long userId) {
        // Managed centrally by shared TenantContext
    }

    public static Long getUserId() {
        com.zaqsa.hospital.shared.security.TenantContext ctx =
                com.zaqsa.hospital.shared.security.TenantContext.get();
        if (ctx == null || ctx.userId() == null || ctx.userId().isBlank()) {
            return null;
        }
        try {
            return Long.parseLong(ctx.userId().trim());
        } catch (NumberFormatException ex) {
            return null;
        }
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
