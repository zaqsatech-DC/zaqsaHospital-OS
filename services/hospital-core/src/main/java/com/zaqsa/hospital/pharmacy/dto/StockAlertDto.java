package com.zaqsa.hospital.pharmacy.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDate;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class StockAlertDto {

    public enum AlertType {
        LOW_STOCK,
        EXPIRING_SOON,
        EXPIRED
    }

    private AlertType alertType;
    private Long stockItemId;
    private Long drugId;
    private String drugName;
    private String drugCode;
    private Long locationId;
    private String locationName;
    private String batchNumber;
    private Integer currentQuantity;
    private Integer reorderLevel;
    private LocalDate expiryDate;
    private Long daysUntilExpiry;
}
