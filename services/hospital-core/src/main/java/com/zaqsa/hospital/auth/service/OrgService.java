package com.zaqsa.hospital.auth.service;

import com.zaqsa.hospital.auth.dto.*;
import com.zaqsa.hospital.auth.entity.*;
import com.zaqsa.hospital.auth.repository.*;
import com.zaqsa.hospital.pharmacy.entity.StockLocation;
import com.zaqsa.hospital.pharmacy.entity.StockLocationType;
import com.zaqsa.hospital.pharmacy.repository.StockLocationRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.dao.DataAccessException;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.*;
import java.util.stream.Collectors;

@Slf4j
@Service
@RequiredArgsConstructor
public class OrgService {

    private final BranchRepository branchRepository;
    private final DepartmentRepository departmentRepository;
    private final RoleRepository roleRepository;
    private final UserRepository userRepository;
    private final TenantRepository tenantRepository;
    private final PasswordEncoder passwordEncoder;
    private final JdbcTemplate jdbcTemplate;
    private final StockLocationRepository stockLocationRepository;

    // ── Branches ──────────────────────────────────────────────────────────────

    public List<Branch> listBranches(Long tenantId) {
        return branchRepository.findAllByTenantIdOrderByNameAsc(tenantId);
    }

    public Branch getBranch(Long id, Long tenantId) {
        return branchRepository.findByIdAndTenantId(id, tenantId)
                .orElseThrow(() -> new NoSuchElementException("Branch not found: " + id));
    }

    @Transactional
    public Branch createBranch(BranchRequest req) {
        if (branchRepository.existsByTenantIdAndCode(req.getTenantId(), req.getCode())) {
            throw new IllegalArgumentException("Branch code already exists for this tenant: " + req.getCode());
        }
        Branch branch = Branch.builder()
                .uuid(UUID.randomUUID().toString())
                .tenantId(req.getTenantId())
                .name(req.getName())
                .code(req.getCode().toUpperCase())
                .address(req.getAddress())
                .city(req.getCity())
                .state(req.getState())
                .pincode(req.getPincode())
                .phone(req.getPhone())
                .email(req.getEmail())
                .area(req.getArea())
                .imageUrl(req.getImageUrl())
                .bedCapacity(req.getBedCapacity() != null ? req.getBedCapacity().shortValue() : (short) 0)
                .isActive(req.getIsActive() == null || req.getIsActive())
                .build();
        Branch saved = branchRepository.save(branch);
        if (stockLocationRepository.findByBranchIdAndIsActiveTrue(saved.getId()).isEmpty()) {
            stockLocationRepository.save(StockLocation.builder()
                    .branchId(saved.getId())
                    .name(saved.getName() + " — Main Pharmacy")
                    .type(StockLocationType.MAIN_PHARMACY)
                    .isActive(true)
                    .build());
        }
        log.info("AUDIT: Created branch id={} code={} tenantId={}", saved.getId(), saved.getCode(), saved.getTenantId());
        return saved;
    }

    @Transactional
    public Branch updateBranch(Long id, Long tenantId, BranchRequest req) {
        Branch branch = getBranch(id, tenantId);
        if (req.getName() != null)       branch.setName(req.getName());
        if (req.getAddress() != null)    branch.setAddress(req.getAddress());
        if (req.getCity() != null)       branch.setCity(req.getCity());
        if (req.getState() != null)      branch.setState(req.getState());
        if (req.getPincode() != null)    branch.setPincode(req.getPincode());
        if (req.getPhone() != null)      branch.setPhone(req.getPhone());
        if (req.getEmail() != null)      branch.setEmail(req.getEmail());
        if (req.getArea() != null)       branch.setArea(req.getArea());
        if (req.getImageUrl() != null)   branch.setImageUrl(req.getImageUrl());
        if (req.getBedCapacity() != null) branch.setBedCapacity(req.getBedCapacity().shortValue());
        if (req.getIsActive() != null)   branch.setIsActive(req.getIsActive());
        return branchRepository.save(branch);
    }

    // ── Departments ───────────────────────────────────────────────────────────

    public List<Department> listDepartments(Long branchId) {
        return departmentRepository.findAllByBranchIdOrderByNameAsc(branchId);
    }

    public Department getDepartment(Long id, Long branchId) {
        return departmentRepository.findByIdAndBranchId(id, branchId)
                .orElseThrow(() -> new NoSuchElementException("Department not found: " + id));
    }

    @Transactional
    public Department createDepartment(DepartmentRequest req) {
        if (departmentRepository.existsByBranchIdAndCode(req.getBranchId(), req.getCode())) {
            throw new IllegalArgumentException("Department code already exists for this branch: " + req.getCode());
        }
        Department dept = Department.builder()
                .uuid(UUID.randomUUID().toString())
                .branchId(req.getBranchId())
                .name(req.getName())
                .code(req.getCode().toUpperCase())
                .type(Department.DepartmentType.valueOf(req.getType().toUpperCase()))
                .headStaffId(req.getHeadStaffId())
                .summary(req.getSummary())
                .description(req.getDescription())
                .iconKey(req.getIconKey())
                .isActive(req.getIsActive() == null || req.getIsActive())
                .build();
        Department saved = departmentRepository.save(dept);
        log.info("AUDIT: Created department id={} code={} branchId={}", saved.getId(), saved.getCode(), saved.getBranchId());
        return saved;
    }

    @Transactional
    public Department updateDepartment(Long id, Long branchId, DepartmentRequest req) {
        Department dept = getDepartment(id, branchId);
        if (req.getName() != null)        dept.setName(req.getName());
        if (req.getType() != null)        dept.setType(Department.DepartmentType.valueOf(req.getType().toUpperCase()));
        if (req.getHeadStaffId() != null) dept.setHeadStaffId(req.getHeadStaffId());
        if (req.getSummary() != null)     dept.setSummary(req.getSummary());
        if (req.getDescription() != null) dept.setDescription(req.getDescription());
        if (req.getIconKey() != null)     dept.setIconKey(req.getIconKey());
        if (req.getIsActive() != null)    dept.setIsActive(req.getIsActive());
        return departmentRepository.save(dept);
    }

    // ── Roles ─────────────────────────────────────────────────────────────────

    public List<Role> listRoles(Long tenantId) {
        return roleRepository.findAllByTenantId(tenantId);
    }

    public Role getRole(Long id, Long tenantId) {
        return roleRepository.findById(id)
                .filter(r -> r.getTenantId().equals(tenantId))
                .orElseThrow(() -> new NoSuchElementException("Role not found: " + id));
    }

    @Transactional
    public Role createRole(RoleRequest req) {
        if (roleRepository.findByTenantIdAndSlug(req.getTenantId(), req.getSlug()).isPresent()) {
            throw new IllegalArgumentException("Role slug already exists for this tenant: " + req.getSlug());
        }
        Role role = Role.builder()
                .tenantId(req.getTenantId())
                .name(req.getName())
                .slug(req.getSlug())
                .description(req.getDescription())
                .isSystem(false)
                .build();
        Role saved = roleRepository.save(role);
        log.info("AUDIT: Created role id={} slug={} tenantId={}", saved.getId(), saved.getSlug(), saved.getTenantId());
        return saved;
    }

    @Transactional
    public Role updateRole(Long id, Long tenantId, RoleRequest req) {
        Role role = getRole(id, tenantId);
        if (Boolean.TRUE.equals(role.getIsSystem())) {
            throw new IllegalArgumentException("System roles cannot be modified");
        }
        if (req.getName() != null)        role.setName(req.getName());
        if (req.getDescription() != null) role.setDescription(req.getDescription());
        return roleRepository.save(role);
    }

    // ── Users ─────────────────────────────────────────────────────────────────

    public Page<User> listUsers(Long tenantId, Pageable pageable) {
        return userRepository.findAllByTenantIdAndDeletedAtIsNull(tenantId, pageable);
    }

    public User getUser(Long id, Long tenantId) {
        return userRepository.findByIdAndDeletedAtIsNull(id)
                .filter(u -> u.getTenantId().equals(tenantId))
                .orElseThrow(() -> new NoSuchElementException("User not found: " + id));
    }

    @Transactional
    public UserDto updateUser(Long id, Long tenantId, UpdateUserRequest req, AuthService authService) {
        User user = getUser(id, tenantId);
        if (req.getFullName() != null)      user.setFullName(req.getFullName());
        if (req.getEmail() != null)         user.setEmail(req.getEmail());
        if (req.getPhone() != null)         user.setPhone(req.getPhone());
        if (req.getEmployeeId() != null)    user.setEmployeeId(req.getEmployeeId());
        if (req.getBranchId() != null)      user.setBranchId(req.getBranchId());
        if (req.getDepartmentId() != null)  user.setDepartmentId(req.getDepartmentId());
        if (req.getStatus() != null) {
            user.setStatus(User.UserStatus.valueOf(req.getStatus()));
        }
        User saved = userRepository.save(user);
        log.info("AUDIT: Updated user id={} tenantId={}", saved.getId(), saved.getTenantId());
        return authService.toUserDto(saved);
    }

    @Transactional
    public UserDto assignRoles(Long id, Long tenantId, Set<String> roleSlugs, AuthService authService) {
        User user = getUser(id, tenantId);
        Set<Role> roles = roleRepository.findByTenantIdAndSlugIn(tenantId, roleSlugs);
        if (roles.size() != roleSlugs.size()) {
            throw new IllegalArgumentException("One or more role slugs not found for tenant");
        }
        user.setRoles(roles);
        User saved = userRepository.save(user);
        log.info("AUDIT: Assigned roles {} to userId={} tenantId={}", roleSlugs, id, tenantId);
        return authService.toUserDto(saved);
    }

    @Transactional
    public void softDeleteUser(Long id, Long tenantId) {
        User user = getUser(id, tenantId);
        if (user.getRoles().stream().anyMatch(r -> "SUPER_ADMIN".equals(r.getSlug()))) {
            throw new IllegalArgumentException("Cannot delete a super-admin user");
        }
        user.setDeletedAt(LocalDateTime.now());
        user.setStatus(User.UserStatus.INACTIVE);
        userRepository.save(user);
        log.info("AUDIT: Soft-deleted userId={} tenantId={}", id, tenantId);
    }

    public List<Map<String, Object>> listStaffProfilesForTenant(Long tenantId) {
        try {
            return jdbcTemplate.query(
                    """
                    SELECT user_id, designation, specialization, qualification,
                           experience_years, clinical_focus, languages_spoken, photo_url
                    FROM staff_profiles
                    WHERE tenant_id = ? AND is_active = 1
                    """,
                    (rs, rowNum) -> {
                        Map<String, Object> m = new LinkedHashMap<>();
                        m.put("userId", rs.getLong("user_id"));
                        m.put("designation", rs.getString("designation"));
                        m.put("specialization", rs.getString("specialization"));
                        m.put("qualification", rs.getString("qualification"));
                        Object exp = rs.getObject("experience_years");
                        m.put("experienceYears", exp != null ? ((Number) exp).intValue() : null);
                        m.put("clinicalFocus", rs.getString("clinical_focus"));
                        m.put("languagesSpoken", rs.getString("languages_spoken"));
                        m.put("photoUrl", rs.getString("photo_url"));
                        return m;
                    },
                    tenantId
            );
        } catch (DataAccessException ex) {
            log.debug("staff_profiles query unavailable in current schema: {}", ex.getMessage());
            return Collections.emptyList();
        }
    }

    public SuperAdminDtos.QueueSettingsDto getQueueSettings(Long tenantId) {
        Tenant tenant = tenantRepository.findByIdAndDeletedAtIsNull(tenantId)
                .orElseThrow(() -> new NoSuchElementException("Tenant not found: " + tenantId));
        return SuperAdminDtos.QueueSettingsDto.builder()
                .tenantId(tenant.getId())
                .queueMode(Boolean.TRUE.equals(tenant.getQueueMode()))
                .queueOpeningMinutesBefore(tenant.getQueueOpeningMinutesBefore() != null ? tenant.getQueueOpeningMinutesBefore() : 60)
                .timezone(tenant.getTimezone() != null ? tenant.getTimezone() : "Asia/Kolkata")
                .isDemo(Boolean.TRUE.equals(tenant.getIsDemo()))
                .demoIgnoreSessionHours(Boolean.TRUE.equals(tenant.getDemoIgnoreSessionHours()))
                .build();
    }

    @Transactional
    public SuperAdminDtos.QueueSettingsDto updateQueueSettings(Long tenantId, SuperAdminDtos.QueueSettingsDto req) {
        Tenant tenant = tenantRepository.findByIdAndDeletedAtIsNull(tenantId)
                .orElseThrow(() -> new NoSuchElementException("Tenant not found: " + tenantId));
        if (req.getQueueMode() != null) {
            tenant.setQueueMode(req.getQueueMode());
        }
        if (req.getQueueOpeningMinutesBefore() != null) {
            if (req.getQueueOpeningMinutesBefore() < 0 || req.getQueueOpeningMinutesBefore() > 720) {
                throw new IllegalArgumentException("queueOpeningMinutesBefore must be between 0 and 720");
            }
            tenant.setQueueOpeningMinutesBefore(req.getQueueOpeningMinutesBefore());
        }
        if (req.getTimezone() != null && !req.getTimezone().isBlank()) {
            java.time.ZoneId.of(req.getTimezone().trim()); // validates IANA zone id
            tenant.setTimezone(req.getTimezone().trim());
        }
        Tenant saved = tenantRepository.save(tenant);
        log.info("AUDIT: Updated queue settings tenantId={} queueMode={} openingMinBefore={} tz={}",
                tenantId, saved.getQueueMode(), saved.getQueueOpeningMinutesBefore(), saved.getTimezone());
        return SuperAdminDtos.QueueSettingsDto.builder()
                .tenantId(saved.getId())
                .queueMode(Boolean.TRUE.equals(saved.getQueueMode()))
                .queueOpeningMinutesBefore(saved.getQueueOpeningMinutesBefore())
                .timezone(saved.getTimezone())
                .build();
    }
}
