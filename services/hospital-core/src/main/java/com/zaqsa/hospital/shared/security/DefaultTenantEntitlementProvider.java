package com.zaqsa.hospital.shared.security;

import org.springframework.boot.autoconfigure.condition.ConditionalOnMissingBean;
import org.springframework.stereotype.Component;

import java.util.Optional;

/**
 * Fallback entitlement provider active before the auth/subscription module is wired in.
 */
@Component
@ConditionalOnMissingBean(TenantEntitlementProvider.class)
public class DefaultTenantEntitlementProvider implements TenantEntitlementProvider {

    @Override
    public Optional<TenantEntitlementSnapshot> findEntitlements(Long tenantId) {
        return Optional.empty();
    }
}
