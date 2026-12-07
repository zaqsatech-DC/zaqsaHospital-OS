package com.zaqsa.hospital.pharmacy.repository;

import com.zaqsa.hospital.pharmacy.entity.DrugMaster;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.Optional;

@Repository
public interface DrugMasterRepository extends JpaRepository<DrugMaster, Long> {

    Optional<DrugMaster> findByIdAndTenantId(Long id, Long tenantId);

    Optional<DrugMaster> findByDrugCodeAndTenantId(String drugCode, Long tenantId);

    Page<DrugMaster> findAllByTenantIdAndIsActiveTrue(Long tenantId, Pageable pageable);

    Page<DrugMaster> findByTenantIdAndNameContainingIgnoreCaseAndIsActiveTrue(
            Long tenantId, String name, Pageable pageable);

    boolean existsByDrugCodeAndTenantId(String drugCode, Long tenantId);
}
