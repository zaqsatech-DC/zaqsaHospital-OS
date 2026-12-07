package com.zaqsa.hospital.patient.service;

import com.zaqsa.hospital.shared.security.TenantContext;
import com.zaqsa.hospital.patient.dto.*;
import com.zaqsa.hospital.patient.entity.*;
import com.zaqsa.hospital.patient.event.PatientEventPublisher;
import com.zaqsa.hospital.patient.exception.DuplicatePatientException;
import com.zaqsa.hospital.patient.exception.PatientNotFoundException;
import com.zaqsa.hospital.patient.mapper.PatientMapper;
import com.zaqsa.hospital.patient.repository.*;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.time.Year;
import java.util.*;

@Slf4j
@Service
@RequiredArgsConstructor
@Transactional
public class PatientService {

    private final PatientRepository patientRepository;
    private final PatientAllergyRepository allergyRepository;
    private final PatientConsentRepository consentRepository;
    private final PatientDocumentRepository documentRepository;
    private final PatientProxyRepository proxyRepository;
    private final PatientMergeAuditRepository mergeAuditRepository;
    private final RegistrationConfigService registrationConfigService;
    private final PatientMapper patientMapper;
    private final PatientEventPublisher eventPublisher;

    @Value("${zaqsa.patient.uhid.default-branch-code:GEN}")
    private String defaultBranchCode;

    public PatientDto register(PatientRegistrationRequest request) {
        String tenantId = TenantContext.requireTenantId();
        PatientRegistrationConfig cfg = registrationConfigService.getOrCreateEntity();

        normalizeRequest(request);
        validateRegistrationBusinessRules(request, cfg);

        if (!request.isBypassDuplicateCheck() && !request.isTemporaryEmergency()) {
            List<PatientSearchResponse> duplicates = checkDuplicates(request);
            if (!duplicates.isEmpty()) {
                throw new DuplicatePatientException(
                        "Potential duplicate patient found for name/DOB, mobile number, ABHA, or national ID",
                        duplicates.stream().map(PatientSearchResponse::getId).toList()
                );
            }
        }

        Patient patient = patientMapper.toEntity(request);
        patient.setTenantId(tenantId);
        patient.setStatus(Patient.PatientStatus.ACTIVE);
        patient.setUhid(generateUHID(tenantId, resolveBranchCode(request.getBranchCode(), request.getBranchId())));

        if (request.isTemporaryEmergency()) {
            String tempId = (request.getTemporaryIdentifier() != null && !request.getTemporaryIdentifier().isBlank())
                    ? request.getTemporaryIdentifier().trim().toUpperCase()
                    : generateTempIdentifier(tenantId);
            patient.setTemporaryEmergency(true);
            patient.setTemporaryIdentifier(tempId);
            if (isBlank(patient.getFirstName())) {
                patient.setFirstName("Unknown");
            }
            if (isBlank(patient.getLastName())) {
                patient.setLastName(tempId);
            }
        }

        if (request.getDateOfBirth() == null && (request.isAgeEstimated() || request.getEstimatedAge() != null)) {
            patient.setAgeEstimated(true);
            patient.setEstimatedAge(request.getEstimatedAge());
            patient.setEstimatedAgeUnit(
                    request.getEstimatedAgeUnit() != null ? request.getEstimatedAgeUnit() : cfg.getDefaultAgeUnit()
            );
        } else if (request.getDateOfBirth() == null && request.isTemporaryEmergency()) {
            patient.setAgeEstimated(true);
            if (patient.getEstimatedAgeUnit() == null) {
                patient.setEstimatedAgeUnit(cfg.getDefaultAgeUnit());
            }
        }

        if (isBlank(patient.getPhone())) {
            patient.setPhone(null);
            patient.setPhoneUnavailable(true);
            if (isBlank(patient.getPhoneUnavailableReason()) && request.isTemporaryEmergency()) {
                patient.setPhoneUnavailableReason("Temporary emergency identity");
            }
        }

        if (isBlank(patient.getCountry())) {
            patient.setCountry(cfg.getDefaultCountry() != null ? cfg.getDefaultCountry() : "India");
        }
        if (isBlank(patient.getPreferredLanguage())) {
            patient.setPreferredLanguage(cfg.getDefaultLanguage() != null ? cfg.getDefaultLanguage() : "English");
        }

        if (patient.isBloodGroupVerified() && !isBlank(patient.getBloodGroup())) {
            patient.setBloodGroupVerifiedBy("Staff verification");
            patient.setBloodGroupVerifiedAt(Instant.now());
        } else {
            patient.setBloodGroupVerified(false);
            patient.setBloodGroupVerifiedBy(null);
            patient.setBloodGroupVerifiedAt(null);
        }

        if (request.getInitialAllergies() != null && !request.getInitialAllergies().isEmpty()) {
            List<PatientAllergy> allergies = request.getInitialAllergies().stream()
                    .map(dto -> {
                        PatientAllergy allergy = patientMapper.toAllergyEntity(dto);
                        allergy.setTenantId(tenantId);
                        allergy.setPatient(patient);
                        return allergy;
                    })
                    .toList();
            patient.getAllergies().addAll(allergies);
            patient.setAllergyStatus(Patient.AllergyStatus.KNOWN);
        } else if (request.getAllergyStatus() != null) {
            patient.setAllergyStatus(request.getAllergyStatus());
        } else {
            patient.setAllergyStatus(Patient.AllergyStatus.UNKNOWN);
        }

        if (request.getInitialConsents() != null && !request.getInitialConsents().isEmpty()) {
            List<PatientConsent> consents = request.getInitialConsents().stream()
                    .map(dto -> {
                        PatientConsent consent = patientMapper.toConsentEntity(dto);
                        consent.setTenantId(tenantId);
                        consent.setPatient(patient);
                        if (consent.getGrantedAt() == null) {
                            consent.setGrantedAt(Instant.now());
                        }
                        if (consent.getStatus() == null) {
                            consent.setStatus(PatientConsent.ConsentStatus.GRANTED);
                        }
                        return consent;
                    })
                    .toList();
            patient.getConsents().addAll(consents);
        }

        Patient saved = patientRepository.save(patient);
        log.info("Registered patient id={} uhid={} tempEmergency={} tenantId={}",
                saved.getId(), saved.getUhid(), saved.isTemporaryEmergency(), tenantId);

        eventPublisher.publishPatientRegistered(saved);
        return toEnrichedDto(saved);
    }

    @Transactional(readOnly = true)
    public PatientDto findById(UUID id) {
        String tenantId = TenantContext.requireTenantId();
        Patient patient = patientRepository.findByIdAndTenantId(id, tenantId)
                .orElseThrow(() -> new PatientNotFoundException(id));
        return toEnrichedDto(patient);
    }

    @Transactional(readOnly = true)
    public PatientDto findByUhid(String uhid) {
        String tenantId = TenantContext.requireTenantId();
        Patient patient = patientRepository.findByUhidAndTenantId(uhid, tenantId)
                .orElseThrow(() -> new PatientNotFoundException("UHID " + uhid));
        return toEnrichedDto(patient);
    }

    @Transactional(readOnly = true)
    public PagedResponse<PatientSearchResponse> search(String query, Pageable pageable) {
        String tenantId = TenantContext.requireTenantId();
        String sanitizedQuery = query == null ? "" : query.trim();
        Page<PatientSearchResponse> page = patientRepository
                .searchByName(tenantId, sanitizedQuery, pageable)
                .map(patientMapper::toSearchResponse);
        return PagedResponse.from(page);
    }

    public PatientDto updateDemographics(UUID id, PatientRegistrationRequest request) {
        String tenantId = TenantContext.requireTenantId();
        Patient patient = patientRepository.findByIdAndTenantId(id, tenantId)
                .orElseThrow(() -> new PatientNotFoundException(id));
        PatientRegistrationConfig cfg = registrationConfigService.getOrCreateEntity();

        normalizeRequest(request);
        validateRegistrationBusinessRules(request, cfg);

        String previousBg = patient.getBloodGroup();
        boolean requestedVerified = request.isBloodGroupVerified();
        patientMapper.updateDemographics(request, patient);

        if (isBlank(request.getPhone())) {
            patient.setPhone(null);
            patient.setPhoneUnavailable(request.isPhoneUnavailable() || isBlank(patient.getPhone()));
        } else {
            patient.setPhoneUnavailable(false);
            patient.setPhoneUnavailableReason(null);
        }

        if (!Objects.equals(previousBg, patient.getBloodGroup()) && !requestedVerified) {
            patient.setBloodGroupVerified(false);
            patient.setBloodGroupVerifiedBy(null);
            patient.setBloodGroupVerifiedAt(null);
        } else if (requestedVerified && !isBlank(patient.getBloodGroup())) {
            patient.setBloodGroupVerified(true);
            if (patient.getBloodGroupVerifiedAt() == null) {
                patient.setBloodGroupVerifiedAt(Instant.now());
            }
            if (isBlank(patient.getBloodGroupVerifiedBy())) {
                patient.setBloodGroupVerifiedBy("Staff verification");
            }
        }

        Patient updated = patientRepository.save(patient);
        log.info("Updated demographics for patient id={} uhid={} tenantId={}", updated.getId(), updated.getUhid(), tenantId);

        eventPublisher.publishPatientUpdated(updated);
        return toEnrichedDto(updated);
    }

    public PatientDto verifyBloodGroup(UUID id, String bloodGroup, boolean verified, String verifiedBy) {
        String tenantId = TenantContext.requireTenantId();
        Patient patient = patientRepository.findByIdAndTenantId(id, tenantId)
                .orElseThrow(() -> new PatientNotFoundException(id));
        if (bloodGroup != null && !bloodGroup.isBlank()) {
            String normalizedBg = bloodGroup.trim().toUpperCase();
            if (!normalizedBg.matches("^(A|B|AB|O)[+-]$")) {
                throw new IllegalStateException("Blood group must be a valid ABO/Rh type (e.g. O+, AB-).");
            }
            patient.setBloodGroup(normalizedBg);
        }
        if (verified && isBlank(patient.getBloodGroup())) {
            throw new IllegalStateException("Select a valid blood group before marking it clinically verified.");
        }
        patient.setBloodGroupVerified(verified);
        patient.setBloodGroupVerifiedBy(verified ? (isBlank(verifiedBy) ? "Clinician / Lab" : verifiedBy.trim()) : null);
        patient.setBloodGroupVerifiedAt(verified ? Instant.now() : null);
        return toEnrichedDto(patientRepository.save(patient));
    }

    public PatientDto updateAllergyStatus(UUID id, Patient.AllergyStatus status) {
        String tenantId = TenantContext.requireTenantId();
        Patient patient = patientRepository.findByIdAndTenantId(id, tenantId)
                .orElseThrow(() -> new PatientNotFoundException(id));
        if (status == null) {
            throw new IllegalStateException("Allergy status is required (KNOWN, NONE_KNOWN, or UNKNOWN).");
        }
        List<PatientAllergy> activeAllergies = allergyRepository.findByPatientIdAndTenantIdAndActiveTrue(id, tenantId);
        if (status == Patient.AllergyStatus.NONE_KNOWN && !activeAllergies.isEmpty()) {
            throw new IllegalStateException("Cannot set status to NONE_KNOWN while active allergies exist.");
        }
        patient.setAllergyStatus(status);
        return toEnrichedDto(patientRepository.save(patient));
    }

    @Transactional(readOnly = true)
    public List<PatientSearchResponse> checkDuplicates(PatientRegistrationRequest request) {
        String tenantId = TenantContext.requireTenantId();
        normalizeRequest(request);
        if (isBlank(request.getFirstName()) && isBlank(request.getPhone())
                && isBlank(request.getAbhaNumber()) && isBlank(request.getNationalIdNumber())) {
            return List.of();
        }
        List<Patient> matches = patientRepository.findPotentialDuplicates(
                tenantId,
                emptyToNull(request.getFirstName()),
                emptyToNull(request.getLastName()),
                request.getDateOfBirth(),
                emptyToNull(request.getPhone()),
                emptyToNull(request.getAbhaNumber()),
                emptyToNull(request.getNationalIdType()),
                emptyToNull(request.getNationalIdNumber())
        );
        return matches.stream()
                .map(patientMapper::toSearchResponse)
                .toList();
    }

    @Transactional(readOnly = true)
    public List<DuplicateGroupDto> findDuplicateClusters() {
        String tenantId = TenantContext.requireTenantId();
        List<Patient> activePatients = patientRepository
                .findByTenantIdAndStatusNotOrderByCreatedAtDesc(tenantId, Patient.PatientStatus.MERGED);

        List<DuplicateGroupDto> groups = new ArrayList<>();
        Set<String> seenPairs = new HashSet<>();

        // Group by ABHA
        Map<String, List<Patient>> byAbha = new LinkedHashMap<>();
        // Group by National ID
        Map<String, List<Patient>> byNationalId = new LinkedHashMap<>();
        // Group by Full Name + DOB
        Map<String, List<Patient>> byNameDob = new LinkedHashMap<>();
        // Group by Phone + DOB (or Phone + First Name)
        Map<String, List<Patient>> byPhoneName = new LinkedHashMap<>();

        for (Patient p : activePatients) {
            if (!isBlank(p.getAbhaNumber())) {
                byAbha.computeIfAbsent(p.getAbhaNumber().trim(), k -> new ArrayList<>()).add(p);
            }
            if (!isBlank(p.getNationalIdType()) && !isBlank(p.getNationalIdNumber())) {
                String key = p.getNationalIdType().trim().toUpperCase() + ":" + p.getNationalIdNumber().trim().toUpperCase();
                byNationalId.computeIfAbsent(key, k -> new ArrayList<>()).add(p);
            }
            if (!p.isTemporaryEmergency() && !isBlank(p.getFirstName()) && !isBlank(p.getLastName()) && p.getDateOfBirth() != null) {
                String key = p.getFirstName().trim().toLowerCase() + "|" + p.getLastName().trim().toLowerCase() + "|" + p.getDateOfBirth();
                byNameDob.computeIfAbsent(key, k -> new ArrayList<>()).add(p);
            }
            if (!isBlank(p.getPhone()) && !p.isTemporaryEmergency() && !isBlank(p.getFirstName())) {
                String key = p.getPhone().trim() + "|" + p.getFirstName().trim().toLowerCase();
                byPhoneName.computeIfAbsent(key, k -> new ArrayList<>()).add(p);
            }
        }

        collectCluster("Matching ABHA Number", byAbha, groups, seenPairs);
        collectCluster("Matching National ID", byNationalId, groups, seenPairs);
        collectCluster("Matching Full Name & Date of Birth", byNameDob, groups, seenPairs);
        collectCluster("Matching Mobile Number & First Name", byPhoneName, groups, seenPairs);

        return groups;
    }

    public PatientMergeResponse mergePatients(PatientMergeRequest request) {
        String tenantId = TenantContext.requireTenantId();
        if (Objects.equals(request.getSourcePatientId(), request.getTargetPatientId())) {
            throw new IllegalStateException("Source and target patient cannot be the same record.");
        }

        Patient source = patientRepository.findByIdAndTenantId(request.getSourcePatientId(), tenantId)
                .orElseThrow(() -> new PatientNotFoundException(request.getSourcePatientId()));
        Patient target = patientRepository.findByIdAndTenantId(request.getTargetPatientId(), tenantId)
                .orElseThrow(() -> new PatientNotFoundException(request.getTargetPatientId()));

        if (source.getStatus() == Patient.PatientStatus.MERGED) {
            throw new IllegalStateException("Source patient " + source.getUhid() + " has already been merged.");
        }
        if (target.getStatus() == Patient.PatientStatus.MERGED) {
            throw new IllegalStateException("Target patient " + target.getUhid() + " is already merged and cannot receive records.");
        }

        boolean preferSrc = request.isPreferSourceDemographics();
        if ((preferSrc && !isBlank(source.getFirstName()) && !source.isTemporaryEmergency())
                || (isBlank(target.getFirstName()) || "Unknown".equalsIgnoreCase(target.getFirstName()))) {
            if (!isBlank(source.getFirstName()) && !"Unknown".equalsIgnoreCase(source.getFirstName())) {
                target.setFirstName(source.getFirstName());
            }
        }
        if ((preferSrc && !isBlank(source.getLastName()) && !source.isTemporaryEmergency())
                || (isBlank(target.getLastName()) || target.isTemporaryEmergency())) {
            if (!isBlank(source.getLastName()) && !Objects.equals(source.getLastName(), source.getTemporaryIdentifier())) {
                target.setLastName(source.getLastName());
                target.setTemporaryEmergency(false);
            }
        }
        if (target.getDateOfBirth() == null && source.getDateOfBirth() != null) {
            target.setDateOfBirth(source.getDateOfBirth());
            target.setAgeEstimated(false);
        } else if (target.getEstimatedAge() == null && source.getEstimatedAge() != null) {
            target.setAgeEstimated(source.isAgeEstimated());
            target.setEstimatedAge(source.getEstimatedAge());
            target.setEstimatedAgeUnit(source.getEstimatedAgeUnit());
        }
        if (isBlank(target.getPhone()) && !isBlank(source.getPhone())) {
            target.setPhone(source.getPhone());
            target.setPhoneUnavailable(false);
            target.setPhoneUnavailableReason(null);
        }
        if (isBlank(target.getEmail()) && !isBlank(source.getEmail())) target.setEmail(source.getEmail());
        if (isBlank(target.getAddressLine1()) && !isBlank(source.getAddressLine1())) target.setAddressLine1(source.getAddressLine1());
        if (isBlank(target.getCity()) && !isBlank(source.getCity())) target.setCity(source.getCity());
        if (isBlank(target.getState()) && !isBlank(source.getState())) target.setState(source.getState());
        if (isBlank(target.getPostalCode()) && !isBlank(source.getPostalCode())) target.setPostalCode(source.getPostalCode());
        if (isBlank(target.getAbhaNumber()) && !isBlank(source.getAbhaNumber())) {
            target.setAbhaNumber(source.getAbhaNumber());
            target.setAbhaVerified(target.isAbhaVerified() || source.isAbhaVerified());
        }
        if (isBlank(target.getAbhaAddress()) && !isBlank(source.getAbhaAddress())) target.setAbhaAddress(source.getAbhaAddress());
        if (isBlank(target.getGuardianName()) && !isBlank(source.getGuardianName())) {
            target.setGuardianName(source.getGuardianName());
            target.setGuardianRelation(source.getGuardianRelation());
            target.setGuardianPhone(source.getGuardianPhone());
        }
        if (isBlank(target.getEmergencyContactName()) && !isBlank(source.getEmergencyContactName())) {
            target.setEmergencyContactName(source.getEmergencyContactName());
            target.setEmergencyContactPhone(source.getEmergencyContactPhone());
            target.setEmergencyContactRelation(source.getEmergencyContactRelation());
        }
        if (isBlank(target.getInsuranceProvider()) && !isBlank(source.getInsuranceProvider())) {
            target.setInsuranceProvider(source.getInsuranceProvider());
            target.setInsurancePolicyNumber(source.getInsurancePolicyNumber());
            target.setInsuranceGroupNumber(source.getInsuranceGroupNumber());
            target.setInsuranceValidUntil(source.getInsuranceValidUntil());
        }
        if ((isBlank(target.getBloodGroup()) && !isBlank(source.getBloodGroup()))
                || (!target.isBloodGroupVerified() && source.isBloodGroupVerified())) {
            target.setBloodGroup(source.getBloodGroup());
            target.setBloodGroupVerified(source.isBloodGroupVerified());
            target.setBloodGroupVerifiedBy(source.getBloodGroupVerifiedBy());
            target.setBloodGroupVerifiedAt(source.getBloodGroupVerifiedAt());
        }
        if (isBlank(target.getPhotoUrl()) && !isBlank(source.getPhotoUrl())) {
            target.setPhotoUrl(source.getPhotoUrl());
        }

        // Reconcile allergies status: KNOWN > NONE_KNOWN > UNKNOWN
        List<PatientAllergy> srcAllergies = allergyRepository.findByPatientIdAndTenantIdOrderByCreatedAtDesc(source.getId(), tenantId);
        for (PatientAllergy a : srcAllergies) {
            a.setPatient(target);
            allergyRepository.save(a);
        }
        if (!srcAllergies.isEmpty() || source.getAllergyStatus() == Patient.AllergyStatus.KNOWN) {
            target.setAllergyStatus(Patient.AllergyStatus.KNOWN);
        } else if (target.getAllergyStatus() == Patient.AllergyStatus.UNKNOWN
                && source.getAllergyStatus() == Patient.AllergyStatus.NONE_KNOWN) {
            target.setAllergyStatus(Patient.AllergyStatus.NONE_KNOWN);
        }

        // Reassign consents
        List<PatientConsent> srcConsents = consentRepository.findByPatientIdAndTenantIdOrderByGrantedAtDesc(source.getId(), tenantId);
        for (PatientConsent c : srcConsents) {
            c.setPatient(target);
            consentRepository.save(c);
        }

        // Reassign active documents
        List<PatientDocument> srcDocs = documentRepository.findByPatientIdAndTenantIdAndActiveTrueOrderByCreatedAtDesc(source.getId(), tenantId);
        for (PatientDocument d : srcDocs) {
            d.setPatient(target);
            documentRepository.save(d);
        }

        // Reassign proxies
        List<PatientProxy> srcProxies = proxyRepository.findByPatientIdAndTenantIdAndActiveTrue(source.getId(), tenantId);
        for (PatientProxy px : srcProxies) {
            px.setPatient(target);
            proxyRepository.save(px);
        }

        Instant now = Instant.now();
        String actor = isBlank(request.getMergedBy()) ? "Staff" : request.getMergedBy().trim();
        source.setStatus(Patient.PatientStatus.MERGED);
        source.setMergedIntoPatientId(target.getId());
        source.setMergedAt(now);
        source.setMergedBy(actor);
        patientRepository.save(source);
        Patient savedTarget = patientRepository.save(target);

        PatientMergeAudit audit = mergeAuditRepository.save(PatientMergeAudit.builder()
                .tenantId(tenantId)
                .sourcePatientId(source.getId())
                .sourceUhid(source.getUhid())
                .targetPatientId(savedTarget.getId())
                .targetUhid(savedTarget.getUhid())
                .reason(request.getReason())
                .mergedBy(actor)
                .transferredAllergies(srcAllergies.size())
                .transferredConsents(srcConsents.size())
                .transferredDocuments(srcDocs.size())
                .build());

        log.info("Merged source patient {} ({}) into target {} ({})", source.getUhid(), source.getId(), savedTarget.getUhid(), savedTarget.getId());
        eventPublisher.publishPatientUpdated(savedTarget);

        return PatientMergeResponse.builder()
                .auditId(audit.getId())
                .sourcePatientId(source.getId())
                .sourceUhid(source.getUhid())
                .targetPatientId(savedTarget.getId())
                .targetUhid(savedTarget.getUhid())
                .transferredAllergies(srcAllergies.size())
                .transferredConsents(srcConsents.size())
                .transferredDocuments(srcDocs.size())
                .mergedAt(now)
                .targetPatient(toEnrichedDto(savedTarget))
                .build();
    }

    private void collectCluster(String reason,
                                Map<String, List<Patient>> buckets,
                                List<DuplicateGroupDto> out,
                                Set<String> seenPairs) {
        for (List<Patient> list : buckets.values()) {
            if (list.size() < 2) continue;
            List<String> ids = list.stream().map(p -> p.getId().toString()).sorted().toList();
            String sig = String.join(",", ids);
            if (!seenPairs.add(sig)) continue;
            out.add(DuplicateGroupDto.builder()
                    .matchReason(reason)
                    .candidates(list.stream().map(patientMapper::toSearchResponse).toList())
                    .build());
        }
    }

    private PatientDto toEnrichedDto(Patient p) {
        PatientDto dto = patientMapper.toDto(p);
        String tenantId = p.getTenantId();
        dto.setDocuments(
                documentRepository.findByPatientIdAndTenantIdAndActiveTrueOrderByCreatedAtDesc(p.getId(), tenantId)
                        .stream()
                        .map(patientMapper::toDocumentDto)
                        .toList()
        );
        return dto;
    }

    private void validateRegistrationBusinessRules(PatientRegistrationRequest req, PatientRegistrationConfig cfg) {
        if (!req.isTemporaryEmergency()) {
            if (isBlank(req.getFirstName())) {
                throw new IllegalStateException("First name is required unless registering a temporary emergency identity.");
            }
            if (isBlank(req.getLastName())) {
                throw new IllegalStateException("Last name is required unless registering a temporary emergency identity.");
            }
        }
        if (req.getDateOfBirth() == null) {
            if (req.getEstimatedAge() != null) {
                if (!cfg.isAllowEstimatedAge()) {
                    throw new IllegalStateException("Estimated age is disabled in hospital registration configuration; enter exact DOB.");
                }
            } else if (!req.isTemporaryEmergency()) {
                throw new IllegalStateException("Date of birth or estimated age is required.");
            }
        }
        if (!req.isTemporaryEmergency()) {
            if (cfg.getAddressMode() == PatientRegistrationConfig.AddressMode.REQUIRED
                    && (isBlank(req.getAddressLine1()) || isBlank(req.getCity()))) {
                throw new IllegalStateException("Address line 1 and city are required by hospital configuration.");
            }
            if (cfg.getAddressMode() == PatientRegistrationConfig.AddressMode.CITY_ONLY
                    && isBlank(req.getCity())) {
                throw new IllegalStateException("City is required by hospital configuration.");
            }
        }
    }

    private void normalizeRequest(PatientRegistrationRequest r) {
        r.setBranchCode(emptyToNull(r.getBranchCode()));
        r.setTemporaryIdentifier(emptyToNull(r.getTemporaryIdentifier()));
        r.setFirstName(emptyToNull(r.getFirstName()));
        r.setMiddleName(emptyToNull(r.getMiddleName()));
        r.setLastName(emptyToNull(r.getLastName()));
        r.setBloodGroup(r.getBloodGroup() != null && !r.getBloodGroup().isBlank() ? r.getBloodGroup().trim().toUpperCase() : null);
        r.setPhone(emptyToNull(r.getPhone()));
        r.setPhoneUnavailableReason(emptyToNull(r.getPhoneUnavailableReason()));
        r.setAlternatePhone(emptyToNull(r.getAlternatePhone()));
        r.setEmail(emptyToNull(r.getEmail()));
        r.setAddressLine1(emptyToNull(r.getAddressLine1()));
        r.setAddressLine2(emptyToNull(r.getAddressLine2()));
        r.setCity(emptyToNull(r.getCity()));
        r.setState(emptyToNull(r.getState()));
        r.setPostalCode(emptyToNull(r.getPostalCode()));
        r.setCountry(emptyToNull(r.getCountry()));
        r.setPreferredLanguage(emptyToNull(r.getPreferredLanguage()));
        r.setNationalIdType(emptyToNull(r.getNationalIdType()));
        r.setNationalIdNumber(emptyToNull(r.getNationalIdNumber()));
        r.setAbhaNumber(emptyToNull(r.getAbhaNumber()));
        r.setAbhaAddress(emptyToNull(r.getAbhaAddress()));
        r.setGuardianName(emptyToNull(r.getGuardianName()));
        r.setGuardianRelation(emptyToNull(r.getGuardianRelation()));
        r.setGuardianPhone(emptyToNull(r.getGuardianPhone()));
        r.setEmergencyContactName(emptyToNull(r.getEmergencyContactName()));
        r.setEmergencyContactPhone(emptyToNull(r.getEmergencyContactPhone()));
        r.setEmergencyContactRelation(emptyToNull(r.getEmergencyContactRelation()));
        r.setInsuranceProvider(emptyToNull(r.getInsuranceProvider()));
        r.setInsurancePolicyNumber(emptyToNull(r.getInsurancePolicyNumber()));
        r.setInsuranceGroupNumber(emptyToNull(r.getInsuranceGroupNumber()));
    }

    private String emptyToNull(String val) {
        return (val == null || val.isBlank()) ? null : val.trim();
    }

    private boolean isBlank(String val) {
        return val == null || val.isBlank();
    }

    public synchronized String generateUHID(String tenantId, String branchCode) {
        String normalizedBranch = (branchCode == null || branchCode.isBlank())
                ? defaultBranchCode
                : branchCode.trim().toUpperCase();
        String year = String.valueOf(Year.now().getValue());
        String prefix = normalizedBranch + year;

        Long maxSeq = patientRepository.findMaxUhidSequenceByPrefix(tenantId, prefix);
        long nextSeq = (maxSeq == null ? 0L : maxSeq) + 1L;
        String candidate = prefix + String.format("%06d", nextSeq);

        while (patientRepository.existsByUhidAndTenantId(candidate, tenantId)) {
            nextSeq++;
            candidate = prefix + String.format("%06d", nextSeq);
        }
        return candidate;
    }

    private synchronized String generateTempIdentifier(String tenantId) {
        String year = String.valueOf(Year.now().getValue());
        String prefix = "EMG-" + year + "-";
        int seq = 1;
        String candidate = prefix + String.format("%04d", seq);
        while (patientRepository.existsByTemporaryIdentifierAndTenantId(candidate, tenantId)) {
            seq++;
            candidate = prefix + String.format("%04d", seq);
        }
        return candidate;
    }

    private String resolveBranchCode(String branchCode, String branchId) {
        if (branchCode != null && !branchCode.isBlank()) {
            return branchCode.trim().toUpperCase();
        }
        if (branchId != null && !branchId.isBlank()) {
            String alpha = branchId.replaceAll("[^A-Za-z0-9]", "").toUpperCase();
            if (alpha.length() >= 3) {
                return alpha.substring(0, 3);
            }
            if (!alpha.isEmpty()) {
                return alpha;
            }
        }
        return defaultBranchCode;
    }
}
