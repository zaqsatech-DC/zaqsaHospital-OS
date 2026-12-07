package com.zaqsa.hospital.inventory.repository;

import com.zaqsa.hospital.inventory.entity.BloodGroup;
import com.zaqsa.hospital.inventory.entity.BloodUnit;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

@Repository
public interface BloodUnitRepository extends JpaRepository<BloodUnit, Long> {

    List<BloodUnit> findByBranchIdAndStatus(Long branchId, BloodUnit.Status status);

    List<BloodUnit> findByBranchIdAndBloodGroupAndStatusAndExpiryDateAfter(
            Long branchId, BloodGroup bloodGroup, BloodUnit.Status status, LocalDate date);

    Optional<BloodUnit> findByUnitNumber(String unitNumber);
}
