package com.zaqsa.auth.repository;

import com.zaqsa.auth.entity.TenantFeature;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface TenantFeatureRepository extends JpaRepository<TenantFeature, Long> {
    List<TenantFeature> findAllByTenantId(Long tenantId);
    Optional<TenantFeature> findByTenantIdAndFeatureKey(Long tenantId, String featureKey);
}
