package com.zaqsa.hospital.ipd.entity;

import jakarta.persistence.*;
import lombok.*;
import org.springframework.data.annotation.CreatedDate;
import org.springframework.data.annotation.LastModifiedDate;
import org.springframework.data.jpa.domain.support.AuditingEntityListener;

import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "operation_theatres", indexes = {
        @Index(name = "idx_ot_tenant_branch", columnList = "tenant_id, branch_id"),
        @Index(name = "idx_ot_code", columnList = "tenant_id, theatre_code", unique = true)
})
@EntityListeners(AuditingEntityListener.class)
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class OperationTheatre {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    @Column(name = "id", updatable = false, nullable = false)
    private UUID id;

    @Column(name = "tenant_id", nullable = false, length = 64)
    private String tenantId;

    @Column(name = "branch_id", nullable = false, length = 64)
    private String branchId;

    @Column(name = "theatre_code", nullable = false, length = 32)
    private String theatreCode;

    @Column(name = "name", nullable = false, length = 128)
    private String name;

    @Column(name = "floor", length = 32)
    private String floor;

    @Column(name = "specialty", length = 64)
    private String specialty;

    @Column(name = "has_laminar_flow", nullable = false)
    @Builder.Default
    private Boolean hasLaminarFlow = false;

    @Column(name = "is_active", nullable = false)
    @Builder.Default
    private Boolean isActive = true;

    @CreatedDate
    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    @LastModifiedDate
    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;
}
