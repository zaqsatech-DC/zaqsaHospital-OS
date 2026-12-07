package com.zaqsa.hospital.inventory.dto;

import com.zaqsa.hospital.inventory.entity.PurchaseRequest;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.List;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class PurchaseRequestCreateDto {

    @NotNull(message = "Branch ID is required")
    private Long branchId;

    private Long departmentId;

    @NotNull(message = "Requested by user ID is required")
    private Long requestedBy;

    private PurchaseRequest.Priority priority;

    @NotEmpty(message = "At least one item is required")
    @Valid
    private List<PurchaseRequestItemDto> items;
}
