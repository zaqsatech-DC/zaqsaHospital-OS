package com.zaqsa.hospital.lab.entity;

import jakarta.persistence.*;
import lombok.*;

import java.math.BigDecimal;

@Entity
@Table(
    name = "lab_tests_master",
    uniqueConstraints = @UniqueConstraint(name = "uq_lab_test_tenant_code", columnNames = {"tenant_id", "code"})
)
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class LabTestMaster {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "tenant_id", nullable = false)
    private Long tenantId;

    @Column(nullable = false, length = 255)
    private String name;

    @Column(nullable = false, length = 50)
    private String code;

    /**
     * Lab section / department (e.g., HEMATOLOGY, BIOCHEMISTRY, MICROBIOLOGY).
     */
    @Column(length = 100)
    private String category;

    @Column(name = "specimen_type", length = 100)
    private String specimenType;

    @Column(name = "normal_range", length = 255)
    private String normalRange;

    @Column(length = 50)
    private String unit;

    @Column(name = "tat_hours")
    private Integer tatHours;

    @Column(precision = 10, scale = 2)
    private BigDecimal price;

    @Builder.Default
    @Column(name = "is_active", nullable = false)
    private Boolean isActive = true;
}
