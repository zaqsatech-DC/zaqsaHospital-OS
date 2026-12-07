package com.zaqsa.hospital.inventory.repository;

import com.zaqsa.hospital.inventory.entity.CssdCycle;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface CssdCycleRepository extends JpaRepository<CssdCycle, Long> {

    List<CssdCycle> findByBranchIdOrderByCollectedAtDesc(Long branchId);

    List<CssdCycle> findByBranchIdAndStatusOrderByCollectedAtDesc(Long branchId, CssdCycle.Status status);

    Optional<CssdCycle> findBySetIdBarcode(String setIdBarcode);

    List<CssdCycle> findByCycleNumber(String cycleNumber);
}
