package com.zaqsa.hospital.pharmacy.repository;

import com.zaqsa.hospital.pharmacy.entity.StockLocation;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface StockLocationRepository extends JpaRepository<StockLocation, Long> {

    List<StockLocation> findByBranchIdAndIsActiveTrue(Long branchId);

    @Query("SELECT sl FROM StockLocation sl WHERE sl.isActive = true AND sl.branchId IN " +
           "(SELECT b.id FROM Branch b WHERE b.tenantId = :tenantId) ORDER BY sl.id ASC")
    List<StockLocation> findActiveByTenantId(@Param("tenantId") Long tenantId);

    @Query("SELECT sl FROM StockLocation sl WHERE sl.id = :id AND sl.branchId IN " +
           "(SELECT b.id FROM Branch b WHERE b.tenantId = :tenantId)")
    Optional<StockLocation> findByIdAndTenantId(@Param("id") Long id, @Param("tenantId") Long tenantId);
}
