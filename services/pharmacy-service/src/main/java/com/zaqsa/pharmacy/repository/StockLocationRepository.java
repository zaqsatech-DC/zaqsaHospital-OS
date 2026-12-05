package com.zaqsa.pharmacy.repository;

import com.zaqsa.pharmacy.entity.StockLocation;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface StockLocationRepository extends JpaRepository<StockLocation, Long> {

    List<StockLocation> findByBranchIdAndIsActiveTrue(Long branchId);
}
