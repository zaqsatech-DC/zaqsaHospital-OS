package com.zaqsa.hospital.radiology.repository;

import com.zaqsa.hospital.radiology.entity.RadiologyReport;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface RadiologyReportRepository extends JpaRepository<RadiologyReport, Long> {

    Optional<RadiologyReport> findByOrderIdAndIsCurrentTrue(Long orderId);

    Optional<RadiologyReport> findTopByOrderIdOrderByVersionDesc(Long orderId);

    List<RadiologyReport> findByOrderIdOrderByVersionDesc(Long orderId);

    @Modifying
    @Query("UPDATE RadiologyReport r SET r.isCurrent = false WHERE r.orderId = :orderId AND r.isCurrent = true")
    int markPreviousVersionsNotCurrent(@Param("orderId") Long orderId);
}
