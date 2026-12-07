package com.zaqsa.hospital.auth.entity;

import jakarta.persistence.*;
import lombok.*;
import org.hibernate.annotations.UpdateTimestamp;

import java.math.BigDecimal;
import java.time.LocalDateTime;

@Entity
@Table(name = "tenant_subscriptions")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class TenantSubscription {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "tenant_id", nullable = false, unique = true)
    private Long tenantId;

    @Column(name = "plan_code", nullable = false, length = 32)
    @Builder.Default
    private String planCode = "ENTERPRISE";

    @Column(name = "subscription_status", nullable = false, length = 32)
    @Builder.Default
    private String subscriptionStatus = "ACTIVE";

    @Column(name = "billing_cycle", nullable = false, length = 20)
    @Builder.Default
    private String billingCycle = "ANNUAL";

    @Column(name = "monthly_price_inr", nullable = false, precision = 10, scale = 2)
    @Builder.Default
    private BigDecimal monthlyPriceInr = new BigDecimal("25000.00");

    @Column(name = "max_branches", nullable = false)
    @Builder.Default
    private Integer maxBranches = 10;

    @Column(name = "max_users", nullable = false)
    @Builder.Default
    private Integer maxUsers = 500;

    @Column(name = "starts_at", nullable = false)
    @Builder.Default
    private LocalDateTime startsAt = LocalDateTime.now();

    @Column(name = "expires_at")
    private LocalDateTime expiresAt;

    @Column(name = "notes", length = 500)
    private String notes;

    @Column(name = "updated_by", length = 100)
    private String updatedBy;

    @UpdateTimestamp
    @Column(name = "updated_at", nullable = false)
    private LocalDateTime updatedAt;
}
