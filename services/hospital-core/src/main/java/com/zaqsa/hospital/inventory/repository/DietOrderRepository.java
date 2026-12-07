package com.zaqsa.hospital.inventory.repository;

import com.zaqsa.hospital.inventory.entity.DietOrder;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface DietOrderRepository extends JpaRepository<DietOrder, Long> {

    List<DietOrder> findByPatientIdOrderByEffectiveFromDesc(Long patientId);

    List<DietOrder> findByPatientIdAndStatus(Long patientId, DietOrder.Status status);
}
