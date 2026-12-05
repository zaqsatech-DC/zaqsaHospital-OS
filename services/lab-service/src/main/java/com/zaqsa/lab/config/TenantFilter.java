package com.zaqsa.lab.config;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import lombok.extern.slf4j.Slf4j;
import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;

@Slf4j
@Component
@Order(Ordered.HIGHEST_PRECEDENCE)
public class TenantFilter extends OncePerRequestFilter {

    public static final String TENANT_HEADER = "X-Tenant-Id";
    public static final String USER_HEADER = "X-User-Id";

    @Override
    protected boolean shouldNotFilter(HttpServletRequest request) {
        String path = request.getRequestURI();
        return path.startsWith("/actuator")
                || path.startsWith("/swagger-ui")
                || path.startsWith("/v3/api-docs");
    }

    @Override
    protected void doFilterInternal(
            HttpServletRequest request,
            HttpServletResponse response,
            FilterChain filterChain
    ) throws ServletException, IOException {
        String tenantHeader = request.getHeader(TENANT_HEADER);
        if (tenantHeader == null || tenantHeader.isBlank()) {
            response.sendError(HttpStatus.BAD_REQUEST.value(), "Missing required header: " + TENANT_HEADER);
            return;
        }

        try {
            Long tenantId = Long.parseLong(tenantHeader.trim());
            TenantContext.setTenantId(tenantId);

            String userHeader = request.getHeader(USER_HEADER);
            if (userHeader != null && !userHeader.isBlank()) {
                TenantContext.setUserId(Long.parseLong(userHeader.trim()));
            }

            filterChain.doFilter(request, response);
        } catch (NumberFormatException ex) {
            log.warn("Invalid numeric header in request: {}", ex.getMessage());
            response.sendError(HttpStatus.BAD_REQUEST.value(), "Invalid X-Tenant-Id or X-User-Id header format");
        } finally {
            TenantContext.clear();
        }
    }
}
