package com.zaqsa.hospital.lab.repository;

import com.zaqsa.hospital.lab.entity.LabTestMaster;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface LabTestMasterRepository extends JpaRepository<LabTestMaster, Long> {

    Optional<LabTestMaster> findByIdAndTenantId(Long id, Long tenantId);

    Optional<LabTestMaster> findByCodeAndTenantId(String code, Long tenantId);

    List<LabTestMaster> findByTenantIdAndIsActiveTrueOrderByNameAsc(Long tenantId);

    List<LabTestMaster> findByTenantIdAndCategoryIgnoreCaseAndIsActiveTrueOrderByNameAsc(Long tenantId, String category);
}
