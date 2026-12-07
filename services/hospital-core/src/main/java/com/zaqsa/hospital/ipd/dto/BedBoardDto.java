package com.zaqsa.hospital.ipd.dto;

import com.zaqsa.hospital.ipd.entity.WardType;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.List;
import java.util.UUID;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class BedBoardDto {

    private String tenantId;
    private String branchId;
    private long totalBeds;
    private long availableBeds;
    private long occupiedBeds;
    private long reservedBeds;
    private long beingCleanedBeds;
    private long maintenanceBeds;
    private double occupancyRatePercent;
    private List<WardSummary> wards;

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class WardSummary {
        private UUID wardId;
        private String wardCode;
        private String wardName;
        private WardType wardType;
        private String floor;
        private long totalBeds;
        private long available;
        private long occupied;
        private long reserved;
        private long beingCleaned;
        private long maintenance;
        private double occupancyPercent;
        private List<BedDto> beds;
    }
}
