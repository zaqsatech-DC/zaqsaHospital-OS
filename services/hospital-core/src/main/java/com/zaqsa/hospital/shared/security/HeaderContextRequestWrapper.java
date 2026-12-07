package com.zaqsa.hospital.shared.security;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletRequestWrapper;

import java.util.Collections;
import java.util.Enumeration;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.Map;
import java.util.Set;

/**
 * Strips any client-supplied internal context headers (preventing header spoofing) and
 * exposes verified context values injected by {@link JwtAuthenticationFilter}, so
 * migrated controllers using {@code @RequestHeader("X-Tenant-Id")} / {@code "X-User-Id"}
 * continue working without rewriting signatures.
 */
public class HeaderContextRequestWrapper extends HttpServletRequestWrapper {

    public static final String X_USER_ID = "X-User-Id";
    public static final String X_TENANT_ID = "X-Tenant-Id";
    public static final String X_USER_ROLES = "X-User-Roles";
    public static final String X_USER_ROLE = "X-User-Role";
    public static final String X_BRANCH_ID = "X-Branch-Id";
    public static final String X_TENANT_TIMEZONE = "X-Tenant-Timezone";
    public static final String X_QUEUE_OPENING_MINUTES = "X-Queue-Opening-Minutes";
    public static final String X_DEMO_IGNORE_HOURS = "X-Demo-Ignore-Hours";
    public static final String X_DEMO_TENANT = "X-Demo-Tenant";

    private static final Set<String> CONTROLLED_HEADERS = Set.of(
            X_USER_ID.toLowerCase(),
            X_TENANT_ID.toLowerCase(),
            X_USER_ROLES.toLowerCase(),
            X_USER_ROLE.toLowerCase(),
            X_BRANCH_ID.toLowerCase(),
            X_TENANT_TIMEZONE.toLowerCase(),
            X_QUEUE_OPENING_MINUTES.toLowerCase(),
            X_DEMO_IGNORE_HOURS.toLowerCase(),
            X_DEMO_TENANT.toLowerCase()
    );

    private final Map<String, String> injectedHeaders = new LinkedHashMap<>();

    public HeaderContextRequestWrapper(HttpServletRequest request) {
        super(request);
    }

    public void setContextHeader(String name, String value) {
        if (name == null) {
            return;
        }
        String key = name.toLowerCase();
        if (value == null) {
            injectedHeaders.remove(key);
        } else {
            injectedHeaders.put(key, value);
        }
    }

    @Override
    public String getHeader(String name) {
        if (name == null) {
            return null;
        }
        String key = name.toLowerCase();
        if (CONTROLLED_HEADERS.contains(key)) {
            return injectedHeaders.get(key);
        }
        return super.getHeader(name);
    }

    @Override
    public Enumeration<String> getHeaders(String name) {
        if (name == null) {
            return Collections.emptyEnumeration();
        }
        String key = name.toLowerCase();
        if (CONTROLLED_HEADERS.contains(key)) {
            String value = injectedHeaders.get(key);
            return value == null
                    ? Collections.emptyEnumeration()
                    : Collections.enumeration(Collections.singletonList(value));
        }
        return super.getHeaders(name);
    }

    @Override
    public Enumeration<String> getHeaderNames() {
        Set<String> names = new LinkedHashSet<>();
        Enumeration<String> parentNames = super.getHeaderNames();
        while (parentNames != null && parentNames.hasMoreElements()) {
            String n = parentNames.nextElement();
            if (!CONTROLLED_HEADERS.contains(n.toLowerCase())) {
                names.add(n);
            }
        }
        for (String key : injectedHeaders.keySet()) {
            names.add(canonicalName(key));
        }
        return Collections.enumeration(names);
    }

    private String canonicalName(String lowerKey) {
        return switch (lowerKey) {
            case "x-user-id" -> X_USER_ID;
            case "x-tenant-id" -> X_TENANT_ID;
            case "x-user-roles" -> X_USER_ROLES;
            case "x-user-role" -> X_USER_ROLE;
            case "x-branch-id" -> X_BRANCH_ID;
            case "x-tenant-timezone" -> X_TENANT_TIMEZONE;
            case "x-queue-opening-minutes" -> X_QUEUE_OPENING_MINUTES;
            case "x-demo-ignore-hours" -> X_DEMO_IGNORE_HOURS;
            case "x-demo-tenant" -> X_DEMO_TENANT;
            default -> lowerKey;
        };
    }
}
