package com.zaqsa.hospital.inventory.entity;

import jakarta.persistence.*;
import lombok.*;

import java.math.BigDecimal;
import java.time.LocalDate;

@Entity
@Table(name = "blood_donations", indexes = {
    @Index(name = "idx_blood_group", columnList = "blood_group")
})
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class BloodDonation {

    public enum Status {
        COLLECTED, TESTING, CLEARED, QUARANTINED, DISCARDED
    }

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "branch_id", nullable = false)
    private Long branchId;

    @Column(name = "donor_name", nullable = false, length = 200)
    private String donorName;

    @Column(name = "donor_id_number", length = 50)
    private String donorIdNumber;

    @Convert(converter = BloodGroup.BloodGroupConverter.class)
    @Column(name = "blood_group", nullable = false, length = 5)
    private BloodGroup bloodGroup;

    @Column(name = "donation_date", nullable = false)
    private LocalDate donationDate;

    @Column(name = "volume_ml")
    private Integer volumeMl;

    @Column(name = "hemoglobin", precision = 4, scale = 1)
    private BigDecimal hemoglobin;

    @Builder.Default
    @Column(name = "is_voluntary", nullable = false)
    private Boolean isVoluntary = true;

    @Builder.Default
    @Enumerated(EnumType.STRING)
    @Column(name = "status", nullable = false, length = 20)
    private Status status = Status.COLLECTED;

    @Column(name = "screened_by")
    private Long screenedBy;
}
