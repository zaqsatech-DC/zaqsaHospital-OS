package com.zaqsa.hospital.inventory.dto;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotNull;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;
import java.time.LocalDate;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class PurchaseOrderCreateDto {

    @NotNull(message = "Purchase Request ID is required")
    private Long prId;

    @NotNull(message = "Vendor ID is required")
    private Long vendorId;

    private LocalDate poDate;
    private LocalDate expectedDelivery;

    @NotNull(message = "Total amount is required")
    @DecimalMin(value = "0.01", message = "Total amount must be positive")
    private BigDecimal totalAmount;

    private BigDecimal taxAmount;

    @NotNull(message = "Created by user ID is required")
    private Long createdBy;
}
