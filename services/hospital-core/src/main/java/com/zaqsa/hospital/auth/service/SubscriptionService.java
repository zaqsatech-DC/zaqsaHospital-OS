package com.zaqsa.hospital.auth.service;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.zaqsa.hospital.auth.dto.SuperAdminDtos.*;
import com.zaqsa.hospital.auth.entity.*;
import com.zaqsa.hospital.auth.repository.*;
import com.zaqsa.hospital.pharmacy.entity.StockLocation;
import com.zaqsa.hospital.pharmacy.entity.StockLocationType;
import com.zaqsa.hospital.pharmacy.repository.StockLocationRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.*;

@Slf4j
@Service
@RequiredArgsConstructor
public class SubscriptionService {

    private static final ObjectMapper JSON = new ObjectMapper();

    private final TenantRepository tenantRepository;
    private final TenantSubscriptionRepository subscriptionRepository;
    private final TenantFeatureRepository featureRepository;
    private final BranchRepository branchRepository;
    private final RoleRepository roleRepository;
    private final UserRepository userRepository;
    private final PasswordEncoder passwordEncoder;
    private final StockLocationRepository stockLocationRepository;

    public List<RoleStructureDto> getRoleStructure() {
        return FeatureCatalog.ROLES.stream()
                .map(r -> RoleStructureDto.builder()
                        .slug(r.slug())
                        .displayName(r.displayName())
                        .who(r.who())
                        .responsibilities(r.responsibilities())
                        .platformOnly(r.platformOnly())
                        .build())
                .toList();
    }

    public List<FeatureInfoDto> getFeatureCatalog() {
        return FeatureCatalog.FEATURES.stream()
                .map(f -> FeatureInfoDto.builder()
                        .key(f.key())
                        .name(f.name())
                        .category(f.category())
                        .description(f.description())
                        .enabled(true)
                        .includedInPlans(f.includedInPlans().stream().sorted().toList())
                        .build())
                .toList();
    }

    @Transactional
    public void ensureTenantDefaults(Long tenantId, String defaultPlan) {
        Tenant tenant = tenantRepository.findByIdAndDeletedAtIsNull(tenantId).orElse(null);
        String resolvedPlan = defaultPlan != null
                ? defaultPlan.toUpperCase()
                : (tenant != null ? tenant.getPlan().name() : "ENTERPRISE");

        subscriptionRepository.findByTenantId(tenantId).orElseGet(() -> {
            SubscriptionDefaults defs = defaultsForPlan(resolvedPlan);
            return subscriptionRepository.save(TenantSubscription.builder()
                    .tenantId(tenantId)
                    .planCode(resolvedPlan)
                    .subscriptionStatus("ACTIVE")
                    .billingCycle("ANNUAL")
                    .monthlyPriceInr(defs.monthlyPrice())
                    .maxBranches(defs.maxBranches())
                    .maxUsers(defs.maxUsers())
                    .startsAt(LocalDateTime.now())
                    .expiresAt(LocalDateTime.now().plusYears(1))
                    .updatedBy("SYSTEM_INIT")
                    .build());
        });

        List<TenantFeature> existing = featureRepository.findAllByTenantId(tenantId);
        if (existing.isEmpty()) {
            Set<String> defaults = FeatureCatalog.defaultFeaturesForPlan(resolvedPlan);
            for (FeatureCatalog.FeatureDef f : FeatureCatalog.FEATURES) {
                featureRepository.save(TenantFeature.builder()
                        .tenantId(tenantId)
                        .featureKey(f.key())
                        .enabled(defaults.contains(f.key()))
                        .build());
            }
        }
    }

    @Transactional
    public void ensureRolesForTenant(Long tenantId, boolean includeSuperAdmin) {
        for (FeatureCatalog.RoleTemplate tmpl : FeatureCatalog.ROLES) {
            if (tmpl.platformOnly() && !includeSuperAdmin) {
                continue;
            }
            if (roleRepository.findByTenantIdAndSlug(tenantId, tmpl.slug()).isEmpty()) {
                roleRepository.save(Role.builder()
                        .tenantId(tenantId)
                        .name(tmpl.displayName())
                        .slug(tmpl.slug())
                        .description(tmpl.who() + " — " + tmpl.responsibilities())
                        .isSystem(true)
                        .build());
            }
        }
    }

    @Transactional(readOnly = true)
    public EntitlementsDto getEntitlements(Long tenantId) {
        Tenant tenant = tenantRepository.findByIdAndDeletedAtIsNull(tenantId).orElse(null);
        TenantSubscription sub = subscriptionRepository.findByTenantId(tenantId).orElse(null);
        List<TenantFeature> rows = featureRepository.findAllByTenantId(tenantId);

        String planCode = sub != null
                ? sub.getPlanCode()
                : (tenant != null ? tenant.getPlan().name() : "ENTERPRISE");

        Map<String, Boolean> map = new LinkedHashMap<>();
        if (rows.isEmpty()) {
            Set<String> planDefaults = FeatureCatalog.defaultFeaturesForPlan(planCode);
            for (FeatureCatalog.FeatureDef f : FeatureCatalog.FEATURES) {
                map.put(f.key(), planDefaults.contains(f.key()));
            }
        } else {
            Map<String, Boolean> persisted = new HashMap<>();
            for (TenantFeature tf : rows) {
                persisted.put(tf.getFeatureKey(), Boolean.TRUE.equals(tf.getEnabled()));
            }
            Set<String> planDefaults = FeatureCatalog.defaultFeaturesForPlan(planCode);
            for (FeatureCatalog.FeatureDef f : FeatureCatalog.FEATURES) {
                map.put(f.key(), persisted.getOrDefault(f.key(), planDefaults.contains(f.key())));
            }
        }

        List<String> enabled = map.entrySet().stream()
                .filter(Map.Entry::getValue)
                .map(Map.Entry::getKey)
                .toList();

        return EntitlementsDto.builder()
                .tenantId(tenantId)
                .tenantName(tenant != null ? tenant.getName() : "ZAQSA Hospital #" + tenantId)
                .tenantStatus(tenant != null ? tenant.getStatus().name() : "ACTIVE")
                .planCode(planCode)
                .subscriptionStatus(sub != null ? sub.getSubscriptionStatus() : "ACTIVE")
                .queueMode(tenant != null && Boolean.TRUE.equals(tenant.getQueueMode()))
                .queueOpeningMinutesBefore(tenant != null && tenant.getQueueOpeningMinutesBefore() != null
                        ? tenant.getQueueOpeningMinutesBefore() : 60)
                .timezone(tenant != null && tenant.getTimezone() != null ? tenant.getTimezone() : "Asia/Kolkata")
                .isDemo(tenant != null && Boolean.TRUE.equals(tenant.getIsDemo()))
                .demoIgnoreSessionHours(tenant != null && Boolean.TRUE.equals(tenant.getDemoIgnoreSessionHours()))
                .enabledFeatures(enabled)
                .featureMap(map)
                .build();
    }

    @Transactional
    public List<TenantSummaryDto> listAllTenants() {
        List<Tenant> tenants = tenantRepository.findAllByDeletedAtIsNullOrderByIdAsc();
        List<TenantSummaryDto> out = new ArrayList<>();
        for (Tenant t : tenants) {
            ensureTenantDefaults(t.getId(), t.getPlan().name());
            out.add(toTenantSummary(t));
        }
        return out;
    }

    @Transactional
    public TenantSummaryDto getTenantSummary(Long tenantId) {
        Tenant tenant = tenantRepository.findByIdAndDeletedAtIsNull(tenantId)
                .orElseThrow(() -> new NoSuchElementException("Hospital tenant not found: " + tenantId));
        ensureTenantDefaults(tenant.getId(), tenant.getPlan().name());
        return toTenantSummary(tenant);
    }

    @Transactional
    public TenantSummaryDto createTenant(CreateTenantRequest req, String actor) {
        String rawSlug = (req.getSlug() != null && !req.getSlug().isBlank())
                ? req.getSlug()
                : req.getName().toLowerCase().replaceAll("[^a-z0-9]+", "-").replaceAll("(^-|-$)", "");
        String slug = rawSlug.isEmpty() ? "hospital-" + System.currentTimeMillis() : rawSlug;
        if (tenantRepository.existsBySlug(slug)) {
            slug = slug + "-" + (System.currentTimeMillis() % 10000);
        }

        String planStr = (req.getPlanCode() != null && !req.getPlanCode().isBlank())
                ? req.getPlanCode().trim().toUpperCase()
                : "PROFESSIONAL";
        Tenant.SubscriptionPlan planEnum;
        try {
            planEnum = Tenant.SubscriptionPlan.valueOf(planStr);
        } catch (IllegalArgumentException e) {
            planEnum = Tenant.SubscriptionPlan.CUSTOM;
        }

        Tenant savedTenant = tenantRepository.save(Tenant.builder()
                .uuid(UUID.randomUUID().toString())
                .name(req.getName().trim())
                .slug(slug)
                .plan(planEnum)
                .status(Tenant.TenantStatus.ACTIVE)
                .contactEmail(req.getContactEmail().trim())
                .contactPhone(req.getContactPhone())
                .address(req.getAddress())
                .countryCode("IN")
                .timezone("Asia/Kolkata")
                .build());

        Long tid = savedTenant.getId();
        SubscriptionDefaults defs = defaultsForPlan(planEnum.name());
        subscriptionRepository.save(TenantSubscription.builder()
                .tenantId(tid)
                .planCode(planEnum.name())
                .subscriptionStatus("ACTIVE")
                .billingCycle(req.getBillingCycle() != null ? req.getBillingCycle().toUpperCase() : "ANNUAL")
                .monthlyPriceInr(req.getMonthlyPriceInr() != null ? req.getMonthlyPriceInr() : defs.monthlyPrice())
                .maxBranches(req.getMaxBranches() != null ? req.getMaxBranches() : defs.maxBranches())
                .maxUsers(req.getMaxUsers() != null ? req.getMaxUsers() : defs.maxUsers())
                .startsAt(LocalDateTime.now())
                .expiresAt(LocalDateTime.now().plusYears(1))
                .updatedBy(actor)
                .build());

        Set<String> planDefaults = FeatureCatalog.defaultFeaturesForPlan(planEnum.name());
        for (FeatureCatalog.FeatureDef f : FeatureCatalog.FEATURES) {
            boolean enabled = (req.getFeatures() != null && req.getFeatures().containsKey(f.key()))
                    ? Boolean.TRUE.equals(req.getFeatures().get(f.key()))
                    : planDefaults.contains(f.key());
            featureRepository.save(TenantFeature.builder()
                    .tenantId(tid)
                    .featureKey(f.key())
                    .enabled(enabled)
                    .build());
        }

        // Seed 12 hospital operational roles
        ensureRolesForTenant(tid, false);

        // Create starter branch
        String branchCode = (req.getBranchCode() != null && !req.getBranchCode().isBlank())
                ? req.getBranchCode().trim().toUpperCase()
                : slug.replaceAll("[^a-zA-Z0-9]", "").toUpperCase();
        if (branchCode.length() > 10) branchCode = branchCode.substring(0, 10);
        if (branchCode.isEmpty()) branchCode = "MAIN";

        Branch branch = branchRepository.save(Branch.builder()
                .uuid(UUID.randomUUID().toString())
                .tenantId(tid)
                .name(req.getBranchName() != null && !req.getBranchName().isBlank()
                        ? req.getBranchName().trim()
                        : savedTenant.getName() + " — Main Campus")
                .code(branchCode)
                .city(req.getBranchCity() != null ? req.getBranchCity().trim() : null)
                .address(req.getAddress())
                .phone(req.getContactPhone())
                .email(req.getContactEmail())
                .bedCapacity((short) 50)
                .isActive(true)
                .build());

        if (stockLocationRepository.findByBranchIdAndIsActiveTrue(branch.getId()).isEmpty()) {
            stockLocationRepository.save(StockLocation.builder()
                    .branchId(branch.getId())
                    .name(branch.getName() + " — Main Pharmacy")
                    .type(StockLocationType.MAIN_PHARMACY)
                    .isActive(true)
                    .build());
        }

        // Optional starter Hospital Admin user
        if (req.getAdminUsername() != null && !req.getAdminUsername().isBlank()) {
            Role adminRole = roleRepository.findByTenantIdAndSlug(tid, "HOSPITAL_ADMIN")
                    .orElseThrow(() -> new IllegalStateException("HOSPITAL_ADMIN role not provisioned"));
            if (req.getAdminPassword() == null || req.getAdminPassword().isBlank()) {
                throw new IllegalArgumentException("adminPassword is required when creating a hospital admin account");
            }
            String rawPass = req.getAdminPassword();
            userRepository.save(User.builder()
                    .tenantId(tid)
                    .branchId(branch.getId())
                    .fullName(req.getAdminFullName() != null && !req.getAdminFullName().isBlank()
                            ? req.getAdminFullName().trim()
                            : savedTenant.getName() + " Admin")
                    .email(req.getContactEmail().trim())
                    .phone(req.getContactPhone())
                    .username(req.getAdminUsername().trim())
                    .passwordHash(passwordEncoder.encode(rawPass))
                    .mfaEnabled(false)
                    .status(User.UserStatus.ACTIVE)
                    .passwordChangedAt(LocalDateTime.now())
                    .roles(Set.of(adminRole))
                    .build());
        }

        log.info("AUDIT: ZAQSA Super Admin onboarded tenantId={} name={} plan={} by {}",
                tid, savedTenant.getName(), planEnum, actor);
        return toTenantSummary(savedTenant);
    }

    @Transactional
    public TenantSummaryDto updateSubscription(Long tenantId, UpdateSubscriptionRequest req, String actor) {
        Tenant tenant = tenantRepository.findByIdAndDeletedAtIsNull(tenantId)
                .orElseThrow(() -> new NoSuchElementException("Hospital tenant not found: " + tenantId));
        ensureTenantDefaults(tenantId, tenant.getPlan().name());

        TenantSubscription sub = subscriptionRepository.findByTenantId(tenantId)
                .orElseThrow();

        if (req.getPlanCode() != null && !req.getPlanCode().isBlank()) {
            String planStr = req.getPlanCode().trim().toUpperCase();
            Tenant.SubscriptionPlan planEnum;
            try {
                planEnum = Tenant.SubscriptionPlan.valueOf(planStr);
            } catch (IllegalArgumentException ex) {
                planEnum = Tenant.SubscriptionPlan.CUSTOM;
            }
            tenant.setPlan(planEnum);
            sub.setPlanCode(planEnum.name());

            if (Boolean.TRUE.equals(req.getApplyPlanDefaults())) {
                SubscriptionDefaults defs = defaultsForPlan(planEnum.name());
                if (req.getMonthlyPriceInr() == null) sub.setMonthlyPriceInr(defs.monthlyPrice());
                if (req.getMaxBranches() == null) sub.setMaxBranches(defs.maxBranches());
                if (req.getMaxUsers() == null) sub.setMaxUsers(defs.maxUsers());
                Set<String> defaultKeys = FeatureCatalog.defaultFeaturesForPlan(planEnum.name());
                for (FeatureCatalog.FeatureDef f : FeatureCatalog.FEATURES) {
                    upsertFeature(tenantId, f.key(), defaultKeys.contains(f.key()));
                }
            }
        }

        if (req.getSubscriptionStatus() != null && !req.getSubscriptionStatus().isBlank()) {
            String st = req.getSubscriptionStatus().trim().toUpperCase();
            sub.setSubscriptionStatus(st);
            if ("SUSPENDED".equals(st)) {
                tenant.setStatus(Tenant.TenantStatus.SUSPENDED);
            } else if ("ACTIVE".equals(st) || "TRIAL".equals(st)) {
                tenant.setStatus(Tenant.TenantStatus.ACTIVE);
            }
        }
        if (req.getBillingCycle() != null && !req.getBillingCycle().isBlank()) {
            sub.setBillingCycle(req.getBillingCycle().trim().toUpperCase());
        }
        if (req.getMonthlyPriceInr() != null) sub.setMonthlyPriceInr(req.getMonthlyPriceInr());
        if (req.getMaxBranches() != null) sub.setMaxBranches(req.getMaxBranches());
        if (req.getMaxUsers() != null) sub.setMaxUsers(req.getMaxUsers());
        if (req.getExpiresAt() != null) sub.setExpiresAt(req.getExpiresAt());
        if (req.getNotes() != null) sub.setNotes(req.getNotes());
        sub.setUpdatedBy(actor);

        if (req.getQueueMode() != null) {
            tenant.setQueueMode(req.getQueueMode());
        }
        if (req.getQueueOpeningMinutesBefore() != null && req.getQueueOpeningMinutesBefore() >= 0) {
            tenant.setQueueOpeningMinutesBefore(req.getQueueOpeningMinutesBefore());
        }
        if (req.getTimezone() != null && !req.getTimezone().isBlank()) {
            tenant.setTimezone(req.getTimezone().trim());
        }

        if (req.getFeatures() != null && !req.getFeatures().isEmpty()) {
            for (Map.Entry<String, Boolean> entry : req.getFeatures().entrySet()) {
                upsertFeature(tenantId, entry.getKey().trim().toUpperCase(), Boolean.TRUE.equals(entry.getValue()));
            }
        }

        tenantRepository.save(tenant);
        subscriptionRepository.save(sub);
        log.info("AUDIT: SuperAdmin {} updated subscription tenantId={} plan={} status={}",
                actor, tenantId, sub.getPlanCode(), sub.getSubscriptionStatus());
        return toTenantSummary(tenant);
    }

    @Transactional
    public TenantSummaryDto updateFeatures(Long tenantId, Map<String, Boolean> featureUpdates, String actor) {
        Tenant tenant = tenantRepository.findByIdAndDeletedAtIsNull(tenantId)
                .orElseThrow(() -> new NoSuchElementException("Hospital tenant not found: " + tenantId));
        ensureTenantDefaults(tenantId, tenant.getPlan().name());
        if (featureUpdates != null) {
            for (Map.Entry<String, Boolean> e : featureUpdates.entrySet()) {
                upsertFeature(tenantId, e.getKey().trim().toUpperCase(), Boolean.TRUE.equals(e.getValue()));
            }
        }
        log.info("AUDIT: SuperAdmin {} toggled features for tenantId={}", actor, tenantId);
        return toTenantSummary(tenant);
    }

    @Transactional
    public TenantSummaryDto updateTenantStatus(Long tenantId, String statusStr, String actor) {
        if (tenantId == 1L && "SUSPENDED".equalsIgnoreCase(statusStr)) {
            throw new IllegalArgumentException("Primary platform Tenant #1 cannot be suspended.");
        }
        Tenant tenant = tenantRepository.findByIdAndDeletedAtIsNull(tenantId)
                .orElseThrow(() -> new NoSuchElementException("Hospital tenant not found: " + tenantId));
        Tenant.TenantStatus next = Tenant.TenantStatus.valueOf(statusStr.trim().toUpperCase());
        tenant.setStatus(next);
        tenantRepository.save(tenant);

        subscriptionRepository.findByTenantId(tenantId).ifPresent(sub -> {
            sub.setSubscriptionStatus(next == Tenant.TenantStatus.SUSPENDED ? "SUSPENDED" : "ACTIVE");
            sub.setUpdatedBy(actor);
            subscriptionRepository.save(sub);
        });
        log.info("AUDIT: SuperAdmin {} set tenantId={} status={}", actor, tenantId, next);
        return toTenantSummary(tenant);
    }

    private void upsertFeature(Long tenantId, String key, boolean enabled) {
        TenantFeature tf = featureRepository.findByTenantIdAndFeatureKey(tenantId, key)
                .orElseGet(() -> TenantFeature.builder().tenantId(tenantId).featureKey(key).build());
        tf.setEnabled(enabled);
        featureRepository.save(tf);
    }

    private TenantSummaryDto toTenantSummary(Tenant t) {
        TenantSubscription sub = subscriptionRepository.findByTenantId(t.getId()).orElse(null);
        EntitlementsDto ent = getEntitlements(t.getId());
        Map<String, Boolean> fMap = ent.getFeatureMap();

        List<FeatureInfoDto> featureList = FeatureCatalog.FEATURES.stream()
                .map(f -> FeatureInfoDto.builder()
                        .key(f.key())
                        .name(f.name())
                        .category(f.category())
                        .description(f.description())
                        .enabled(Boolean.TRUE.equals(fMap.get(f.key())))
                        .includedInPlans(f.includedInPlans().stream().sorted().toList())
                        .build())
                .toList();

        SubscriptionDto subDto = sub == null ? null : SubscriptionDto.builder()
                .planCode(sub.getPlanCode())
                .subscriptionStatus(sub.getSubscriptionStatus())
                .billingCycle(sub.getBillingCycle())
                .monthlyPriceInr(sub.getMonthlyPriceInr())
                .maxBranches(sub.getMaxBranches())
                .maxUsers(sub.getMaxUsers())
                .startsAt(sub.getStartsAt())
                .expiresAt(sub.getExpiresAt())
                .notes(sub.getNotes())
                .updatedBy(sub.getUpdatedBy())
                .updatedAt(sub.getUpdatedAt())
                .build();

        return TenantSummaryDto.builder()
                .id(t.getId())
                .uuid(t.getUuid())
                .name(t.getName())
                .slug(t.getSlug())
                .plan(t.getPlan().name())
                .status(t.getStatus().name())
                .contactEmail(t.getContactEmail())
                .contactPhone(t.getContactPhone())
                .address(t.getAddress())
                .countryCode(t.getCountryCode())
                .timezone(t.getTimezone())
                .queueMode(Boolean.TRUE.equals(t.getQueueMode()))
                .queueOpeningMinutesBefore(t.getQueueOpeningMinutesBefore() != null ? t.getQueueOpeningMinutesBefore() : 60)
                .isDemo(Boolean.TRUE.equals(t.getIsDemo()))
                .demoIgnoreSessionHours(Boolean.TRUE.equals(t.getDemoIgnoreSessionHours()))
                .tagline(t.getTagline())
                .aboutText(t.getAboutText())
                .heroHeadline(t.getHeroHeadline())
                .heroSubline(t.getHeroSubline())
                .heroImageUrl(t.getHeroImageUrl())
                .campusImageUrl(t.getCampusImageUrl())
                .logoUrl(t.getLogoUrl())
                .establishedYear(t.getEstablishedYear())
                .facilities(parseFacilities(t.getFacilitiesJson()))
                .emergencyPhone(t.getEmergencyPhone())
                .bookingPhone(t.getBookingPhone())
                .admissionPhone(t.getAdmissionPhone())
                .branchCount(branchRepository.findAllByTenantIdOrderByNameAsc(t.getId()).size())
                .userCount(userRepository.countByTenantIdAndDeletedAtIsNull(t.getId()))
                .subscription(subDto)
                .enabledFeatures(ent.getEnabledFeatures())
                .features(featureList)
                .createdAt(t.getCreatedAt())
                .build();
    }

    private List<String> parseFacilities(String rawJson) {
        if (rawJson == null || rawJson.isBlank()) return List.of();
        try {
            return JSON.readValue(rawJson, new TypeReference<List<String>>() {});
        } catch (Exception e) {
            return List.of();
        }
    }

    private record SubscriptionDefaults(BigDecimal monthlyPrice, int maxBranches, int maxUsers) {}

    private SubscriptionDefaults defaultsForPlan(String plan) {
        return switch (plan == null ? "STARTER" : plan.toUpperCase()) {
            case "ENTERPRISE", "CUSTOM" -> new SubscriptionDefaults(new BigDecimal("49999.00"), 20, 1000);
            case "PROFESSIONAL" -> new SubscriptionDefaults(new BigDecimal("24999.00"), 3, 150);
            default -> new SubscriptionDefaults(new BigDecimal("9999.00"), 1, 25);
        };
    }
}
