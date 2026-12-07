package com.zaqsa.hospital.pharmacy.entity;

import jakarta.persistence.*;
import lombok.*;

@Entity
@Table(
    name = "drug_master",
    uniqueConstraints = {
        @UniqueConstraint(name = "uq_drug_tenant_code", columnNames = {"tenant_id", "drug_code"})
    },
    indexes = {
        @Index(name = "idx_drug_name", columnList = "name")
    }
)
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class DrugMaster {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "tenant_id", nullable = false)
    private Long tenantId;

    @Column(nullable = false, length = 255)
    private String name;

    @Column(name = "generic_name", length = 255)
    private String genericName;

    @Column(name = "brand_name", length = 255)
    private String brandName;

    @Column(name = "drug_code", length = 50)
    private String drugCode;

    @Column(length = 100)
    private String category;

    @Column(length = 100)
    private String form;

    @Column(length = 100)
    private String strength;

    @Column(length = 50)
    private String unit;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    @Builder.Default
    private DrugSchedule schedule = DrugSchedule.PRESCRIPTION;

    @Column(name = "is_narcotic", nullable = false)
    @Builder.Default
    private Boolean isNarcotic = false;

    @Column(name = "reorder_level")
    @Builder.Default
    private Integer reorderLevel = 0;

    @Column(name = "is_active", nullable = false)
    @Builder.Default
    private Boolean isActive = true;
}
