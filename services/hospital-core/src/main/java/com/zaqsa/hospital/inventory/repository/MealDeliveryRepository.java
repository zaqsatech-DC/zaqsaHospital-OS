package com.zaqsa.hospital.inventory.repository;

import com.zaqsa.hospital.inventory.entity.MealDelivery;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.time.LocalDate;
import java.util.List;

@Repository
public interface MealDeliveryRepository extends JpaRepository<MealDelivery, Long> {

    List<MealDelivery> findByPatientIdAndDeliveryDate(Long patientId, LocalDate deliveryDate);

    List<MealDelivery> findByDietOrderId(Long dietOrderId);

    List<MealDelivery> findByDeliveryDateAndStatus(LocalDate deliveryDate, MealDelivery.Status status);
}
