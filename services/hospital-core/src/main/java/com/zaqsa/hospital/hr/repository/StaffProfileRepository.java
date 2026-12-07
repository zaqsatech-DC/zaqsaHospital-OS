package com.zaqsa.hospital.hr.repository;

import com.zaqsa.hospital.hr.entity.StaffProfile;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface StaffProfileRepository extends JpaRepository<StaffProfile, Long> {

    Optional<StaffProfile> findByIdAndTenantId(Long id, Long tenantId);

    Optional<StaffProfile> findByUserIdAndTenantId(Long userId, Long tenantId);

    Optional<StaffProfile> findByEmployeeCodeAndTenantId(String employeeCode, Long tenantId);

    boolean existsByTenantIdAndEmployeeCode(Long tenantId, String employeeCode);

    boolean existsByUserId(Long userId);

    List<StaffProfile> findAllByTenantId(Long tenantId);

    List<StaffProfile> findAllByTenantIdAndIsActiveTrue(Long tenantId);

    List<StaffProfile> findAllByTenantIdAndDepartmentId(Long tenantId, Long departmentId);
}
