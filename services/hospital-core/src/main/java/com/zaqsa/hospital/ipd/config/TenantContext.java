package com.zaqsa.hospital.ipd.config;

public final class TenantContext {

    private TenantContext() {
    }

    public static void setTenantId(String tenantId) {
        // Managed centrally by shared TenantContext
    }

    public static String getTenantId() {
        return com.zaqsa.hospital.shared.security.TenantContext.getCurrentTenant();
    }

    public static void setBranchId(String branchId) {
        // Managed centrally by shared TenantContext
    }

    public static String getBranchId() {
        com.zaqsa.hospital.shared.security.TenantContext ctx =
                com.zaqsa.hospital.shared.security.TenantContext.get();
        return ctx != null && ctx.branchId() != null ? String.valueOf(ctx.branchId()) : "1";
    }

    public static void clear() {
        // Cleared centrally by JwtAuthenticationFilter
    }
}
