package com.zaqsa.hospital.inventory.entity;

import jakarta.persistence.*;
import lombok.*;

import java.time.LocalDate;
import java.util.UUID;

@Entity
@Table(name = "biomedical_assets",
    uniqueConstraints = {
        @UniqueConstraint(name = "uq_asset_branch_code", columnNames = {"branch_id", "asset_code"})
    },
    indexes = {
        @Index(name = "idx_asset_status", columnList = "status")
    }
)
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class BiomedicalAsset {

    public enum Status {
        OPERATIONAL, UNDER_MAINTENANCE, CONDEMNED, CALIBRATION_DUE
    }

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "uuid", nullable = false, unique = true, length = 36)
    private String uuid;

    @Column(name = "branch_id", nullable = false)
    private Long branchId;

    @Column(name = "asset_name", nullable = false, length = 255)
    private String assetName;

    @Column(name = "asset_code", nullable = false, length = 50)
    private String assetCode;

    @Column(name = "make", length = 100)
    private String make;

    @Column(name = "model", length = 100)
    private String model;

    @Column(name = "serial_number", length = 100)
    private String serialNumber;

    @Column(name = "location", length = 255)
    private String location;

    @Column(name = "purchase_date")
    private LocalDate purchaseDate;

    @Column(name = "amc_expiry")
    private LocalDate amcExpiry;

    @Builder.Default
    @Enumerated(EnumType.STRING)
    @Column(name = "status", nullable = false, length = 25)
    private Status status = Status.OPERATIONAL;

    @Column(name = "last_calibrated")
    private LocalDate lastCalibrated;

    @Column(name = "next_calibration")
    private LocalDate nextCalibration;

    @PrePersist
    void prePersist() {
        if (this.uuid == null || this.uuid.isBlank()) {
            this.uuid = UUID.randomUUID().toString();
        }
    }
}
