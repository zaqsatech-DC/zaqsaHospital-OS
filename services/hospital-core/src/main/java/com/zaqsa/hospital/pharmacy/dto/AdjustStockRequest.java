package com.zaqsa.hospital.pharmacy.dto;

import com.zaqsa.hospital.pharmacy.entity.MovementType;
import jakarta.validation.constraints.NotNull;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class AdjustStockRequest {

    @NotNull(message = "stockItemId is required")
    private Long stockItemId;

    /**
     * Positive to add stock, negative to deduct stock.
     */
    @NotNull(message = "quantityDelta is required")
    private Integer quantityDelta;

    /**
     * ADJUSTMENT, WASTAGE, or EXPIRY_WRITE_OFF. Defaults to ADJUSTMENT.
     */
    private MovementType movementType;

    private Long performedBy;

    private String notes;
}
