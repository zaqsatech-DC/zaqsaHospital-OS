package com.zaqsa.billing.config;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;
import java.util.UUID;

@Component
@Order(Ordered.HIGHEST_PRECEDENCE)
public class TenantFilter extends OncePerRequestFilter {

    public static final String TENANT_HEADER = "X-Tenant-Id";
    public static final String ROLE_HEADER = "X-User-Role";

    @Override
    protected boolean shouldNotFilter(HttpServletRequest request) {
        String path = request.getRequestURI();
        return path.startsWith("/actuator")
                || path.startsWith("/v3/api-docs")
                || path.startsWith("/swagger-ui");
    }

    @Override
    protected void doFilterInternal(HttpServletRequest request,
                                    HttpServletResponse response,
                                    FilterChain filterChain) throws ServletException, IOException {
        String tenantHeader = request.getHeader(TENANT_HEADER);
        if (tenantHeader == null || tenantHeader.isBlank()) {
            response.sendError(HttpStatus.BAD_REQUEST.value(), "Missing required header: X-Tenant-Id");
            return;
        }

        try {
            String trimmed = tenantHeader.trim();
            UUID tenantId = trimmed.matches("\\d+")
                    ? new UUID(0L, Long.parseLong(trimmed))
                    : UUID.fromString(trimmed);
            TenantContext.setTenantId(tenantId);
            String roleHeader = request.getHeader(ROLE_HEADER);
            if ((roleHeader == null || roleHeader.isBlank()) && request.getHeader("X-User-Roles") != null) {
                roleHeader = request.getHeader("X-User-Roles").replaceAll("[\\[\\]\"]", "").split(",")[0];
            }
            if (roleHeader != null && !roleHeader.isBlank()) {
                TenantContext.setUserRole(roleHeader.trim().toUpperCase());
            }
            filterChain.doFilter(request, response);
        } catch (IllegalArgumentException ex) {
            response.sendError(HttpStatus.BAD_REQUEST.value(), "Invalid X-Tenant-Id UUID format");
        } finally {
            TenantContext.clear();
        }
    }
}
