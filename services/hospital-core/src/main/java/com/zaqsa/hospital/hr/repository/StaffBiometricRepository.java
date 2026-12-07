package com.zaqsa.hospital.hr.repository;

import com.zaqsa.hospital.hr.entity.BiometricFinger;
import com.zaqsa.hospital.hr.entity.StaffBiometric;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface StaffBiometricRepository extends JpaRepository<StaffBiometric, Long> {

    Optional<StaffBiometric> findByIdAndTenantId(Long id, Long tenantId);

    Optional<StaffBiometric> findByTenantIdAndBiometricTokenAndIsActiveTrue(Long tenantId, String biometricToken);

    Optional<StaffBiometric> findByStaffIdAndFingerIndex(Long staffId, BiometricFinger fingerIndex);

    List<StaffBiometric> findAllByTenantIdAndIsActiveTrueOrderByStaffIdAscIdAsc(Long tenantId);

    List<StaffBiometric> findAllByTenantIdAndStaffIdAndIsActiveTrueOrderByIdAsc(Long tenantId, Long staffId);
}
