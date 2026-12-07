package com.zaqsa.hospital.auth.dto;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;

public final class SuperAdminDtos {

    private SuperAdminDtos() {}

    @Data @Builder @NoArgsConstructor @AllArgsConstructor
    public static class FeatureInfoDto {
        private String key;
        private String name;
        private String category;
        private String description;
        private boolean enabled;
        private List<String> includedInPlans;
    }

    @Data @Builder @NoArgsConstructor @AllArgsConstructor
    public static class RoleStructureDto {
        private String slug;
        private String displayName;
        private String who;
        private String responsibilities;
        private boolean platformOnly;
    }

    @Data @Builder @NoArgsConstructor @AllArgsConstructor
    public static class SubscriptionDto {
        private String planCode;
        private String subscriptionStatus;
        private String billingCycle;
        private BigDecimal monthlyPriceInr;
        private Integer maxBranches;
        private Integer maxUsers;
        private LocalDateTime startsAt;
        private LocalDateTime expiresAt;
        private String notes;
        private String updatedBy;
        private LocalDateTime updatedAt;
    }

    @Data @Builder @NoArgsConstructor @AllArgsConstructor
    public static class TenantSummaryDto {
        private Long id;
        private String uuid;
        private String name;
        private String slug;
        private String plan;
        private String status;
        private String contactEmail;
        private String contactPhone;
        private String address;
        private String countryCode;
        private String timezone;
        private Boolean queueMode;
        private Integer queueOpeningMinutesBefore;
        private Boolean isDemo;
        private Boolean demoIgnoreSessionHours;
        private String tagline;
        private String aboutText;
        private String heroHeadline;
        private String heroSubline;
        private String heroImageUrl;
        private String campusImageUrl;
        private String logoUrl;
        private Integer establishedYear;
        private List<String> facilities;
        private String emergencyPhone;
        private String bookingPhone;
        private String admissionPhone;
        private long branchCount;
        private long userCount;
        private SubscriptionDto subscription;
        private List<String> enabledFeatures;
        private List<FeatureInfoDto> features;
        private LocalDateTime createdAt;
    }

    @Data @Builder @NoArgsConstructor @AllArgsConstructor
    public static class CreateTenantRequest {
        @NotBlank(message = "Hospital name is required")
        @Size(max = 200)
        private String name;

        @Size(max = 100)
        private String slug;

        @NotBlank(message = "Contact email is required")
        @Email(message = "Valid contact email is required")
        private String contactEmail;

        private String contactPhone;
        private String address;
        private String planCode;
        private String billingCycle;
        private BigDecimal monthlyPriceInr;
        private Integer maxBranches;
        private Integer maxUsers;
        private Map<String, Boolean> features;

        // Starter branch + hospital admin account
        private String branchName;
        private String branchCode;
        private String branchCity;
        private String adminFullName;
        private String adminUsername;
        private String adminPassword;
    }

    @Data @Builder @NoArgsConstructor @AllArgsConstructor
    public static class UpdateSubscriptionRequest {
        private String planCode;
        private String subscriptionStatus;
        private String billingCycle;
        private BigDecimal monthlyPriceInr;
        private Integer maxBranches;
        private Integer maxUsers;
        private LocalDateTime expiresAt;
        private String notes;
        private Boolean applyPlanDefaults;
        private Map<String, Boolean> features;
        private Boolean queueMode;
        private Integer queueOpeningMinutesBefore;
        private String timezone;
    }

    @Data @Builder @NoArgsConstructor @AllArgsConstructor
    public static class EntitlementsDto {
        private Long tenantId;
        private String tenantName;
        private String tenantStatus;
        private String planCode;
        private String subscriptionStatus;
        private Boolean queueMode;
        private Integer queueOpeningMinutesBefore;
        private String timezone;
        private Boolean isDemo;
        private Boolean demoIgnoreSessionHours;
        private List<String> enabledFeatures;
        private Map<String, Boolean> featureMap;
    }

    @Data @Builder @NoArgsConstructor @AllArgsConstructor
    public static class QueueSettingsDto {
        private Long tenantId;
        private Boolean queueMode;
        private Integer queueOpeningMinutesBefore;
        private String timezone;
        private Boolean isDemo;
        private Boolean demoIgnoreSessionHours;
    }
}
