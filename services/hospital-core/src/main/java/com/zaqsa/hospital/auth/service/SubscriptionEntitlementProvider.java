package com.zaqsa.hospital.auth.service;

import com.zaqsa.hospital.auth.dto.SuperAdminDtos.EntitlementsDto;
import com.zaqsa.hospital.shared.security.TenantEntitlementProvider;
import com.zaqsa.hospital.shared.security.TenantEntitlementSnapshot;
import lombok.RequiredArgsConstructor;
import org.springframework.context.annotation.Primary;
import org.springframework.stereotype.Component;

import java.util.Optional;

/**
 * In-process entitlement provider wired into {@link SubscriptionService}, replacing
 * the gateway's HTTP call to /internal/entitlements/{tenantId}.
 */
@Primary
@Component
@RequiredArgsConstructor
public class SubscriptionEntitlementProvider implements TenantEntitlementProvider {

    private final SubscriptionService subscriptionService;

    @Override
    public Optional<TenantEntitlementSnapshot> findEntitlements(Long tenantId) {
        if (tenantId == null) {
            return Optional.empty();
        }
        EntitlementsDto dto = subscriptionService.getEntitlements(tenantId);
        if (dto == null) {
            return Optional.empty();
        }
        return Optional.of(new TenantEntitlementSnapshot(
                dto.getTenantId(),
                dto.getTenantName(),
                dto.getTenantStatus(),
                dto.getSubscriptionStatus(),
                dto.getTimezone() != null ? dto.getTimezone() : "Asia/Kolkata",
                dto.getQueueOpeningMinutesBefore() != null ? dto.getQueueOpeningMinutesBefore() : 60,
                Boolean.TRUE.equals(dto.getIsDemo()),
                Boolean.TRUE.equals(dto.getDemoIgnoreSessionHours()),
                dto.getFeatureMap()
        ));
    }
}
