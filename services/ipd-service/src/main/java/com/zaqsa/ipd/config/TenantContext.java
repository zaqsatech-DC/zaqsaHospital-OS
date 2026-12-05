package com.zaqsa.ipd.config;

public final class TenantContext {

    private static final ThreadLocal<String> TENANT_ID = new ThreadLocal<>();
    private static final ThreadLocal<String> BRANCH_ID = new ThreadLocal<>();

    private TenantContext() {
    }

    public static void setTenantId(String tenantId) {
        TENANT_ID.set(tenantId);
    }

    public static String getTenantId() {
        return TENANT_ID.get();
    }

    public static void setBranchId(String branchId) {
        BRANCH_ID.set(branchId);
    }

    public static String getBranchId() {
        return BRANCH_ID.get();
    }

    public static void clear() {
        TENANT_ID.remove();
        BRANCH_ID.remove();
    }
}
