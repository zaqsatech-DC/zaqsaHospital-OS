package com.zaqsa.pharmacy.config;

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

@Component
@Order(Ordered.HIGHEST_PRECEDENCE)
public class TenantFilter extends OncePerRequestFilter {

    public static final String TENANT_HEADER = "X-Tenant-Id";
    public static final String USER_HEADER = "X-User-Id";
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
            Long tenantId = Long.parseLong(tenantHeader.trim());
            TenantContext.setTenantId(tenantId);

            String userHeader = request.getHeader(USER_HEADER);
            if (userHeader != null && !userHeader.isBlank()) {
                TenantContext.setUserId(Long.parseLong(userHeader.trim()));
            }

            String roleHeader = request.getHeader(ROLE_HEADER);
            if (roleHeader != null && !roleHeader.isBlank()) {
                TenantContext.setUserRole(roleHeader.trim().toUpperCase());
            }

            filterChain.doFilter(request, response);
        } catch (NumberFormatException ex) {
            response.sendError(HttpStatus.BAD_REQUEST.value(), "Invalid numeric format for X-Tenant-Id or X-User-Id");
        } finally {
            TenantContext.clear();
        }
    }
}
