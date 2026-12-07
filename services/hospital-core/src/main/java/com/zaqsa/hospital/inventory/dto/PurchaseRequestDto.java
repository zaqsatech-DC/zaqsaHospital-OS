package com.zaqsa.hospital.inventory.dto;

import com.zaqsa.hospital.inventory.entity.PurchaseRequest;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;
import java.util.List;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class PurchaseRequestDto {
    private Long id;
    private String uuid;
    private Long tenantId;
    private Long branchId;
    private Long departmentId;
    private Long requestedBy;
    private PurchaseRequest.Status status;
    private PurchaseRequest.Priority priority;
    private Long approvedBy;
    private LocalDateTime approvedAt;
    private LocalDateTime createdAt;
    private List<PurchaseRequestItemDto> items;
}
