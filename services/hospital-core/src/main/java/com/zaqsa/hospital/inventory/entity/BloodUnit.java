package com.zaqsa.hospital.inventory.entity;

import jakarta.persistence.*;
import lombok.*;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.UUID;

@Entity
@Table(name = "blood_units", indexes = {
    @Index(name = "idx_blood_unit_group_status", columnList = "blood_group, status")
})
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class BloodUnit {

    public enum Component {
        WHOLE_BLOOD, PACKED_RBC, PLATELETS, FFP, CRYOPRECIPITATE
    }

    public enum Status {
        AVAILABLE, RESERVED, ISSUED, DISCARDED, EXPIRED
    }

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "uuid", nullable = false, unique = true, length = 36)
    private String uuid;

    @Column(name = "donation_id", nullable = false)
    private Long donationId;

    @Column(name = "branch_id", nullable = false)
    private Long branchId;

    @Column(name = "unit_number", nullable = false, unique = true, length = 50)
    private String unitNumber;

    @Enumerated(EnumType.STRING)
    @Column(name = "component", nullable = false, length = 25)
    private Component component;

    @Convert(converter = BloodGroup.BloodGroupConverter.class)
    @Column(name = "blood_group", nullable = false, length = 5)
    private BloodGroup bloodGroup;

    @Column(name = "volume_ml")
    private Integer volumeMl;

    @Column(name = "collection_date", nullable = false)
    private LocalDate collectionDate;

    @Column(name = "expiry_date", nullable = false)
    private LocalDate expiryDate;

    @Builder.Default
    @Enumerated(EnumType.STRING)
    @Column(name = "status", nullable = false, length = 20)
    private Status status = Status.AVAILABLE;

    @Column(name = "issued_to")
    private Long issuedTo;

    @Column(name = "issued_at")
    private LocalDateTime issuedAt;

    @PrePersist
    void prePersist() {
        if (this.uuid == null || this.uuid.isBlank()) {
            this.uuid = UUID.randomUUID().toString();
        }
    }
}
