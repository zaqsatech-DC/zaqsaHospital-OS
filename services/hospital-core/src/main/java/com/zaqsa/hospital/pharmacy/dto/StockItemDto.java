package com.zaqsa.hospital.pharmacy.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class StockItemDto {

    private Long id;
    private Long locationId;
    private String locationName;
    private Long drugId;
    private String drugName;
    private String itemName;
    private String itemCode;
    private String batchNumber;
    private LocalDate expiryDate;
    private Integer quantity;
    private BigDecimal mrp;
    private BigDecimal costPrice;
    private String manufacturer;
    private Long supplierId;
    private LocalDateTime receivedAt;
    private Boolean isNarcotic;
    private Integer reorderLevel;
}
