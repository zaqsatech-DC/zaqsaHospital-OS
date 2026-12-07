package com.zaqsa.hospital.inventory.dto;

import com.zaqsa.hospital.inventory.entity.PurchaseOrder;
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
public class PurchaseOrderDto {
    private Long id;
    private String uuid;
    private Long tenantId;
    private Long prId;
    private Long vendorId;
    private String poNumber;
    private LocalDate poDate;
    private LocalDate expectedDelivery;
    private BigDecimal totalAmount;
    private BigDecimal taxAmount;
    private PurchaseOrder.Status status;
    private Long createdBy;
}
