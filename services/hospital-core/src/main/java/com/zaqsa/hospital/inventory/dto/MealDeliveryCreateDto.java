package com.zaqsa.hospital.inventory.dto;

import com.zaqsa.hospital.inventory.entity.MealDelivery;
import jakarta.validation.constraints.NotNull;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDate;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class MealDeliveryCreateDto {

    @NotNull(message = "Diet Order ID is required")
    private Long dietOrderId;

    @NotNull(message = "Meal type is required")
    private MealDelivery.MealType mealType;

    @NotNull(message = "Delivery date is required")
    private LocalDate deliveryDate;

    private String mealIngredients;
    private Long preparedBy;
}
