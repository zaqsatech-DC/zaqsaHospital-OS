package com.zaqsa.hospital.pharmacy.dto;

import com.zaqsa.hospital.pharmacy.entity.MovementType;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;
import java.time.LocalDateTime;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class StockMovementDto {

    private Long id;
    private String uuid;
    private Long locationId;
    private String locationName;
    private Long stockItemId;
    private String itemName;
    private String batchNumber;
    private MovementType movementType;
    private Integer quantity;
    private String referenceType;
    private Long referenceId;
    private BigDecimal unitCost;
    private String notes;
    private Long performedBy;
    private LocalDateTime performedAt;
}
