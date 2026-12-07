package com.zaqsa.hospital.inventory.entity;

import jakarta.persistence.*;
import lombok.*;

import java.time.LocalDate;
import java.time.LocalDateTime;

@Entity
@Table(name = "meal_deliveries", indexes = {
    @Index(name = "idx_meal_patient_date", columnList = "patient_id, delivery_date")
})
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class MealDelivery {

    public enum MealType {
        BREAKFAST, MORNING_SNACK, LUNCH, EVENING_SNACK, DINNER
    }

    public enum Status {
        PLANNED, PREPARED, VERIFIED, DELIVERED, MISSED
    }

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "diet_order_id", nullable = false)
    private Long dietOrderId;

    @Column(name = "patient_id", nullable = false)
    private Long patientId;

    @Enumerated(EnumType.STRING)
    @Column(name = "meal_type", nullable = false, length = 20)
    private MealType mealType;

    @Column(name = "delivery_date", nullable = false)
    private LocalDate deliveryDate;

    @Builder.Default
    @Enumerated(EnumType.STRING)
    @Column(name = "status", nullable = false, length = 20)
    private Status status = Status.PLANNED;

    @Column(name = "prepared_by")
    private Long preparedBy;

    @Column(name = "delivered_by")
    private Long deliveredBy;

    @Column(name = "delivered_at")
    private LocalDateTime deliveredAt;
}
