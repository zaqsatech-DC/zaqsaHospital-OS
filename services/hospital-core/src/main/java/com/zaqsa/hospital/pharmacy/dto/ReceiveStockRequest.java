package com.zaqsa.hospital.pharmacy.dto;

import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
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
public class ReceiveStockRequest {

    @NotNull(message = "locationId is required")
    private Long locationId;

    private Long drugId;

    @NotBlank(message = "itemName is required")
    private String itemName;

    private String itemCode;

    @NotBlank(message = "batchNumber is required")
    private String batchNumber;

    @NotNull(message = "expiryDate is required")
    private LocalDate expiryDate;

    @NotNull(message = "quantity is required")
    @Min(value = 1, message = "Received quantity must be at least 1")
    private Integer quantity;

    private BigDecimal mrp;
    private BigDecimal costPrice;
    private String manufacturer;
    private Long supplierId;
    private Long purchaseOrderId;
    private Long performedBy;
    private String notes;
}
