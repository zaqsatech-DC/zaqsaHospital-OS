package com.zaqsa.hospital.auth.config;

import com.zaqsa.hospital.auth.entity.Role;
import com.zaqsa.hospital.auth.entity.Tenant;
import com.zaqsa.hospital.auth.entity.User;
import com.zaqsa.hospital.auth.repository.RoleRepository;
import com.zaqsa.hospital.auth.repository.TenantRepository;
import com.zaqsa.hospital.auth.repository.UserRepository;
import com.zaqsa.hospital.auth.service.SubscriptionService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.Set;

/**
 * Ensures platform role structure (13 ZAQSA roles), default subscription entitlements,
 * and a default ZAQSA Super Admin operator account exist idempotently on startup.
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class PlatformBootstrapRunner implements ApplicationRunner {

    private final TenantRepository tenantRepository;
    private final RoleRepository roleRepository;
    private final UserRepository userRepository;
    private final SubscriptionService subscriptionService;
    private final PasswordEncoder passwordEncoder;

    @Value("${SUPERADMIN_BOOTSTRAP_PASSWORD:}")
    private String superAdminBootstrapPassword;

    @Value("${SUPERADMIN_BOOTSTRAP_EMAIL:superadmin@zaqsa.local}")
    private String superAdminBootstrapEmail;

    @Override
    @Transactional
    public void run(ApplicationArguments args) {
        for (Tenant tenant : tenantRepository.findAllByDeletedAtIsNullOrderByIdAsc()) {
            boolean isPrimary = Long.valueOf(1L).equals(tenant.getId());
            subscriptionService.ensureRolesForTenant(tenant.getId(), isPrimary);
            subscriptionService.ensureTenantDefaults(tenant.getId(), tenant.getPlan().name());
        }

        if (tenantRepository.findByIdAndDeletedAtIsNull(1L).isPresent()) {
            boolean exists = userRepository.existsByTenantIdAndUsernameAndDeletedAtIsNull(1L, "superadmin");
            if (!exists) {
                if (superAdminBootstrapPassword == null || superAdminBootstrapPassword.isBlank()) {
                    log.warn("SUPERADMIN_BOOTSTRAP_PASSWORD not set; skipping automatic creation of default superadmin user.");
                } else {
                    Role superRole = roleRepository.findByTenantIdAndSlug(1L, "SUPER_ADMIN")
                            .orElseThrow(() -> new IllegalStateException("SUPER_ADMIN role missing for tenant 1"));
                    userRepository.save(User.builder()
                            .tenantId(1L)
                            .branchId(1L)
                            .fullName("ZAQSA Platform Super Admin")
                            .email(superAdminBootstrapEmail)
                            .username("superadmin")
                            .passwordHash(passwordEncoder.encode(superAdminBootstrapPassword))
                            .mfaEnabled(false)
                            .status(User.UserStatus.ACTIVE)
                            .passwordChangedAt(LocalDateTime.now())
                            .roles(Set.of(superRole))
                            .build());
                    log.info("Seeded ZAQSA Super Admin account (username=superadmin, tenantId=1)");
                }
            }
        }
    }
}
