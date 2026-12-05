package com.zaqsa.radiology.repository;

import com.zaqsa.radiology.entity.RadiologyOrder;
import com.zaqsa.radiology.entity.RadiologyOrderStatus;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface RadiologyOrderRepository extends JpaRepository<RadiologyOrder, Long> {

    Optional<RadiologyOrder> findByUuid(String uuid);

    Optional<RadiologyOrder> findByAccessionNumber(String accessionNumber);

    List<RadiologyOrder> findByEncounterIdOrderByOrderedAtDesc(Long encounterId);

    List<RadiologyOrder> findByPatientIdOrderByOrderedAtDesc(Long patientId);

    List<RadiologyOrder> findByStatusOrderByOrderedAtAsc(RadiologyOrderStatus status);

    long countByAccessionNumberStartingWith(String prefix);
}
