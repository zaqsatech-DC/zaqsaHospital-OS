package com.zaqsa.pharmacy.repository;

import com.zaqsa.pharmacy.entity.PharmacyDispense;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface PharmacyDispenseRepository extends JpaRepository<PharmacyDispense, Long> {

    List<PharmacyDispense> findByOrderId(Long orderId);

    List<PharmacyDispense> findByPatientIdOrderByDispensedAtDesc(Long patientId);

    Optional<PharmacyDispense> findByUuid(String uuid);
}
