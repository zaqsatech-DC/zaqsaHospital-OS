package com.zaqsa.hr.config;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.slf4j.MDC;
import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;
import org.springframework.util.StringUtils;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;
import java.util.List;

@Component
@Order(Ordered.HIGHEST_PRECEDENCE)
public class TenantFilter extends OncePerRequestFilter {

    public static final String TENANT_HEADER = "X-Tenant-Id";
    public static final String USER_ID_HEADER = "X-User-Id";
    public static final String USER_ROLE_HEADER = "X-User-Role";

    private static final List<String> EXCLUDED_PREFIXES = List.of(
            "/actuator",
            "/v3/api-docs",
            "/swagger-ui"
    );

    @Override
    protected boolean shouldNotFilter(HttpServletRequest request) {
        String path = request.getRequestURI();
        return EXCLUDED_PREFIXES.stream().anyMatch(path::startsWith);
    }

    @Override
    protected void doFilterInternal(HttpServletRequest request,
                                    HttpServletResponse response,
                                    FilterChain filterChain) throws ServletException, IOException {
        String tenantHeader = request.getHeader(TENANT_HEADER);
        if (!StringUtils.hasText(tenantHeader)) {
            response.sendError(HttpStatus.BAD_REQUEST.value(), "Missing required header: X-Tenant-Id");
            return;
        }

        try {
            long tenantId = Long.parseLong(tenantHeader.trim());
            if (tenantId <= 0) {
                response.sendError(HttpStatus.BAD_REQUEST.value(), "Invalid X-Tenant-Id: must be positive");
                return;
            }
            TenantContext.setTenantId(tenantId);
            MDC.put("tenantId", String.valueOf(tenantId));

            String userIdHeader = request.getHeader(USER_ID_HEADER);
            if (StringUtils.hasText(userIdHeader)) {
                long userId = Long.parseLong(userIdHeader.trim());
                if (userId > 0) {
                    TenantContext.setUserId(userId);
                    MDC.put("userId", String.valueOf(userId));
                }
            }

            String roleHeader = request.getHeader(USER_ROLE_HEADER);
            if (StringUtils.hasText(roleHeader)) {
                String normalizedRole = roleHeader.trim().toUpperCase();
                TenantContext.setUserRole(normalizedRole);
                MDC.put("userRole", normalizedRole);
            }

            filterChain.doFilter(request, response);
        } catch (NumberFormatException ex) {
            response.sendError(HttpStatus.BAD_REQUEST.value(), "Invalid numeric header format for X-Tenant-Id or X-User-Id");
        } finally {
            TenantContext.clear();
            MDC.remove("tenantId");
            MDC.remove("userId");
            MDC.remove("userRole");
        }
    }
}
