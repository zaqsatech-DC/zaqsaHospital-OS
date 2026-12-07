package com.zaqsa.hospital.inventory.entity;

import jakarta.persistence.*;
import lombok.*;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.UUID;

@Entity
@Table(name = "cssd_cycles", indexes = {
    @Index(name = "idx_cssd_status", columnList = "status"),
    @Index(name = "idx_cssd_barcode", columnList = "set_id_barcode")
})
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class CssdCycle {

    public enum SterilizationMethod {
        AUTOCLAVE, ETO, DRY_HEAT, PLASMA, CHEMICAL
    }

    public enum Status {
        COLLECTED, DECONTAMINATED, PACKED, STERILIZED, CYCLE_VERIFIED, RELEASED, ISSUED, RECALLED
    }

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "uuid", nullable = false, unique = true, length = 36)
    private String uuid;

    @Column(name = "branch_id", nullable = false)
    private Long branchId;

    @Column(name = "set_name", nullable = false, length = 255)
    private String setName;

    @Column(name = "set_id_barcode", nullable = false, length = 100)
    private String setIdBarcode;

    @Enumerated(EnumType.STRING)
    @Column(name = "sterilization_method", nullable = false, length = 20)
    private SterilizationMethod sterilizationMethod;

    @Column(name = "cycle_number", length = 100)
    private String cycleNumber;

    @Column(name = "batch_indicator", length = 100)
    private String batchIndicator;

    @Builder.Default
    @Enumerated(EnumType.STRING)
    @Column(name = "status", nullable = false, length = 25)
    private Status status = Status.COLLECTED;

    @Column(name = "collected_at")
    private LocalDateTime collectedAt;

    @Column(name = "sterilized_at")
    private LocalDateTime sterilizedAt;

    @Column(name = "released_at")
    private LocalDateTime releasedAt;

    @Column(name = "expiry_date")
    private LocalDate expiryDate;

    @Column(name = "issued_to", length = 255)
    private String issuedTo;

    @Column(name = "reference_procedure")
    private Long referenceProcedure;

    @Column(name = "performed_by")
    private Long performedBy;

    @PrePersist
    void prePersist() {
        if (this.uuid == null || this.uuid.isBlank()) {
            this.uuid = UUID.randomUUID().toString();
        }
        if (this.collectedAt == null) {
            this.collectedAt = LocalDateTime.now();
        }
    }
}
