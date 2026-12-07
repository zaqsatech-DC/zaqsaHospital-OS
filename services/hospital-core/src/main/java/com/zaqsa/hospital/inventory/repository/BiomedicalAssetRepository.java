package com.zaqsa.hospital.inventory.repository;

import com.zaqsa.hospital.inventory.entity.BiomedicalAsset;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

@Repository
public interface BiomedicalAssetRepository extends JpaRepository<BiomedicalAsset, Long> {

    List<BiomedicalAsset> findByBranchIdOrderByAssetNameAsc(Long branchId);

    List<BiomedicalAsset> findByBranchIdAndStatus(Long branchId, BiomedicalAsset.Status status);

    List<BiomedicalAsset> findByBranchIdAndNextCalibrationBefore(Long branchId, LocalDate date);

    Optional<BiomedicalAsset> findByBranchIdAndAssetCode(Long branchId, String assetCode);
}
