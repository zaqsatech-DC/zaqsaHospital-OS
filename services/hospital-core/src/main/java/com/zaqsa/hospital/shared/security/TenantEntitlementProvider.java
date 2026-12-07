package com.zaqsa.hospital.shared.security;

import java.util.Optional;

/**
 * SPI implemented by the auth/subscription module to resolve tenant entitlements in-process.
 */
public interface TenantEntitlementProvider {

    Optional<TenantEntitlementSnapshot> findEntitlements(Long tenantId);
}
