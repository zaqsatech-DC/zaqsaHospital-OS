package com.zaqsa.hospital.inventory.dto;

import com.zaqsa.hospital.inventory.entity.MealDelivery;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDate;
import java.time.LocalDateTime;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class MealDeliveryDto {
    private Long id;
    private Long dietOrderId;
    private Long patientId;
    private MealDelivery.MealType mealType;
    private LocalDate deliveryDate;
    private MealDelivery.Status status;
    private Long preparedBy;
    private Long deliveredBy;
    private LocalDateTime deliveredAt;
}
