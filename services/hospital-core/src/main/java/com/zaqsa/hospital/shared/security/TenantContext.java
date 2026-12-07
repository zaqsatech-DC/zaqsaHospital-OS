package com.zaqsa.hospital.shared.security;

import org.springframework.web.context.request.RequestContextHolder;
import org.springframework.web.context.request.ServletRequestAttributes;

import java.util.Collections;
import java.util.List;
import java.util.function.Supplier;

/**
 * Per-request verified user, tenant, branch, and queue configuration context.
 */
public record TenantContext(
        String userId,
        Long tenantId,
        Long branchId,
        List<String> roles,
        String primaryRole,
        String timezone,
        int queueOpeningMinutesBefore,
        boolean demoIgnoreSessionHours,
        boolean demoTenant
) {
    public static final String REQUEST_ATTRIBUTE = "zaqsa.tenantContext";
    private static final ThreadLocal<TenantContext> HOLDER = new ThreadLocal<>();

    public TenantContext {
        roles = roles == null ? Collections.emptyList() : List.copyOf(roles);
    }

    public static void set(TenantContext context) {
        HOLDER.set(context);
    }

    public static TenantContext get() {
        return HOLDER.get();
    }

    public static void clear() {
        HOLDER.remove();
    }

    public static String getCurrentTenant() {
        TenantContext ctx = HOLDER.get();
        if (ctx != null && ctx.tenantId() != null) {
            return String.valueOf(ctx.tenantId());
        }
        var attrs = RequestContextHolder.getRequestAttributes();
        if (attrs instanceof ServletRequestAttributes sra) {
            String header = sra.getRequest().getHeader(HeaderContextRequestWrapper.X_TENANT_ID);
            if (header != null && !header.isBlank()) {
                return header.trim();
            }
        }
        return null;
    }

    public static String getTenantId() {
        return getCurrentTenant();
    }

    public static String requireTenantId() {
        String tenantId = getCurrentTenant();
        if (tenantId == null || tenantId.isBlank()) {
            throw new IllegalStateException("Tenant ID is not set in the current context");
        }
        return tenantId;
    }

    public static <T> T runAsTenant(Long tenantId, Supplier<T> action) {
        TenantContext previous = HOLDER.get();
        try {
            HOLDER.set(new TenantContext(
                    previous != null ? previous.userId() : "0",
                    tenantId,
                    previous != null ? previous.branchId() : 1L,
                    previous != null ? previous.roles() : Collections.emptyList(),
                    previous != null ? previous.primaryRole() : "",
                    previous != null ? previous.timezone() : "Asia/Kolkata",
                    previous != null ? previous.queueOpeningMinutesBefore() : 60,
                    previous != null && previous.demoIgnoreSessionHours(),
                    previous != null && previous.demoTenant()
            ));
            return action.get();
        } finally {
            if (previous == null) {
                HOLDER.remove();
            } else {
                HOLDER.set(previous);
            }
        }
    }
}
