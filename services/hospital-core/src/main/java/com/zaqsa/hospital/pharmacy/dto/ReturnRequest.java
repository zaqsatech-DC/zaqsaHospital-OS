package com.zaqsa.hospital.pharmacy.dto;

import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ReturnRequest {

    @NotNull(message = "dispenseId or stockItemId is required")
    private Long stockItemId;

    private Long dispenseId;

    private Long medicationOrderId;

    @NotNull(message = "quantity is required")
    @Min(value = 1, message = "Return quantity must be at least 1")
    private Integer quantity;

    private Long performedBy;

    private String reason;
}
