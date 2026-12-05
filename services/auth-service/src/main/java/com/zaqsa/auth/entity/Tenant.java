package com.zaqsa.auth.entity;

import jakarta.persistence.*;
import lombok.*;
import org.hibernate.annotations.CreationTimestamp;
import org.hibernate.annotations.UpdateTimestamp;

import java.time.LocalDateTime;
import java.util.UUID;

@Entity
@Table(name = "tenants")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class Tenant {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "uuid", nullable = false, unique = true, columnDefinition = "CHAR(36)")
    @Builder.Default
    private String uuid = UUID.randomUUID().toString();

    @Column(name = "name", nullable = false, length = 200)
    private String name;

    @Column(name = "slug", nullable = false, unique = true, length = 100)
    private String slug;

    @Enumerated(EnumType.STRING)
    @Column(name = "plan", nullable = false, columnDefinition = "ENUM('STARTER','PROFESSIONAL','ENTERPRISE','CUSTOM')")
    @Builder.Default
    private SubscriptionPlan plan = SubscriptionPlan.STARTER;

    @Enumerated(EnumType.STRING)
    @Column(name = "status", nullable = false, columnDefinition = "ENUM('PENDING','ACTIVE','SUSPENDED','TERMINATED')")
    @Builder.Default
    private TenantStatus status = TenantStatus.ACTIVE;

    @Column(name = "contact_email", nullable = false, length = 255)
    private String contactEmail;

    @Column(name = "contact_phone", length = 20)
    private String contactPhone;

    @Column(name = "address", columnDefinition = "TEXT")
    private String address;

    @Column(name = "country_code", nullable = false, columnDefinition = "CHAR(2)")
    @Builder.Default
    private String countryCode = "IN";

    @Column(name = "timezone", nullable = false, length = 50)
    @Builder.Default
    private String timezone = "Asia/Kolkata";

    @CreationTimestamp
    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt;

    @UpdateTimestamp
    @Column(name = "updated_at", nullable = false)
    private LocalDateTime updatedAt;

    @Column(name = "deleted_at")
    private LocalDateTime deletedAt;

    public enum SubscriptionPlan {
        STARTER, PROFESSIONAL, ENTERPRISE, CUSTOM
    }

    public enum TenantStatus {
        PENDING, ACTIVE, SUSPENDED, TERMINATED
    }
}
