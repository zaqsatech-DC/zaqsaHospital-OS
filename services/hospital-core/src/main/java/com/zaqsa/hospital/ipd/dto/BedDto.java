package com.zaqsa.hospital.ipd.dto;

import com.zaqsa.hospital.ipd.entity.BedStatus;
import com.zaqsa.hospital.ipd.entity.BedType;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class BedDto {
    private UUID id;
    private UUID wardId;
    private String wardName;
    private String wardCode;
    private String bedNumber;
    private String roomNumber;
    private BedType bedType;
    private BedStatus status;
    private BigDecimal dailyRate;
    private Boolean hasOxygen;
    private Boolean hasVentilator;
    private Boolean hasMonitor;
    private Boolean isIsolation;
    private UUID currentPatientId;
    private UUID currentAdmissionId;
    private Instant reservedUntil;
    private String reservedBy;
    private Instant lastCleanedAt;
    private String cleaningVerifiedBy;
}
