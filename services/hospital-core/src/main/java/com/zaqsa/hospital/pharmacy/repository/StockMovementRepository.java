package com.zaqsa.hospital.pharmacy.repository;

import com.zaqsa.hospital.pharmacy.entity.MovementType;
import com.zaqsa.hospital.pharmacy.entity.StockMovement;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface StockMovementRepository extends JpaRepository<StockMovement, Long> {

    Page<StockMovement> findByStockItemIdOrderByPerformedAtDesc(Long stockItemId, Pageable pageable);

    Page<StockMovement> findByLocationIdOrderByPerformedAtDesc(Long locationId, Pageable pageable);

    List<StockMovement> findByReferenceTypeAndReferenceId(String referenceType, Long referenceId);

    Page<StockMovement> findByMovementTypeOrderByPerformedAtDesc(MovementType movementType, Pageable pageable);
}
