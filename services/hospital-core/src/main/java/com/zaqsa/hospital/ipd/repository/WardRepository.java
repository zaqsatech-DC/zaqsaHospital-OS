package com.zaqsa.hospital.ipd.repository;

import com.zaqsa.hospital.ipd.entity.Ward;
import com.zaqsa.hospital.ipd.entity.WardType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

@Repository
public interface WardRepository extends JpaRepository<Ward, UUID> {

    List<Ward> findByTenantIdAndIsActiveTrueOrderByNameAsc(String tenantId);

    List<Ward> findByTenantIdAndBranchIdAndIsActiveTrueOrderByNameAsc(String tenantId, String branchId);

    List<Ward> findByTenantIdAndWardTypeAndIsActiveTrue(String tenantId, WardType wardType);

    Optional<Ward> findByIdAndTenantId(UUID id, String tenantId);

    Optional<Ward> findByTenantIdAndWardCode(String tenantId, String wardCode);
}
