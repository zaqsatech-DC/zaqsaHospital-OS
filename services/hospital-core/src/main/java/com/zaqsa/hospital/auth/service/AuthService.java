package com.zaqsa.hospital.auth.service;

import com.zaqsa.hospital.auth.dto.*;
import com.zaqsa.hospital.auth.entity.RefreshToken;
import com.zaqsa.hospital.auth.entity.Role;
import com.zaqsa.hospital.auth.entity.User;
import com.zaqsa.hospital.auth.repository.RefreshTokenRepository;
import com.zaqsa.hospital.auth.repository.RoleRepository;
import com.zaqsa.hospital.auth.repository.UserRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.authentication.DisabledException;
import org.springframework.security.authentication.LockedException;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.SecureRandom;
import java.time.LocalDateTime;
import java.util.Base64;
import java.util.HexFormat;
import java.util.Set;
import java.util.stream.Collectors;

@Slf4j
@Service
@RequiredArgsConstructor
public class AuthService {

    private static final SecureRandom SECURE_RANDOM = new SecureRandom();

    private final UserRepository userRepository;
    private final RoleRepository roleRepository;
    private final RefreshTokenRepository refreshTokenRepository;
    private final JwtService jwtService;
    private final MfaService mfaService;
    private final PasswordEncoder passwordEncoder;
    private final SubscriptionService subscriptionService;

    @Transactional
    public LoginResponse login(LoginRequest request, String ipAddress) {
        User user = userRepository
                .findByTenantIdAndUsernameAndDeletedAtIsNull(request.getTenantId(), request.getUsername())
                .orElseGet(() -> {
                    // Allow ZAQSA Super Admin on platform tenant #1 to authenticate regardless of entered tenant selector
                    if (!Long.valueOf(1L).equals(request.getTenantId())) {
                        return userRepository.findByTenantIdAndUsernameAndDeletedAtIsNull(1L, request.getUsername())
                                .filter(u -> u.getRoles().stream().anyMatch(r -> "SUPER_ADMIN".equals(r.getSlug())))
                                .orElse(null);
                    }
                    return null;
                });

        if (user == null) {
            log.warn("AUDIT: Failed login (user not found) tenantId={} username={} ip={}",
                    request.getTenantId(), request.getUsername(), ipAddress);
            throw new BadCredentialsException("Invalid username or password");
        }

        validateUserStatus(user, ipAddress);

        if (!passwordEncoder.matches(request.getPassword(), user.getPasswordHash())) {
            log.warn("AUDIT: Failed login (bad password) userId={} tenantId={} ip={}",
                    user.getId(), user.getTenantId(), ipAddress);
            throw new BadCredentialsException("Invalid username or password");
        }

        boolean isSuperAdmin = user.getRoles().stream().anyMatch(r -> "SUPER_ADMIN".equals(r.getSlug()));
        if (!isSuperAdmin) {
            SuperAdminDtos.EntitlementsDto ent = subscriptionService.getEntitlements(user.getTenantId());
            if ("SUSPENDED".equals(ent.getTenantStatus()) || "TERMINATED".equals(ent.getTenantStatus())
                    || "SUSPENDED".equals(ent.getSubscriptionStatus())) {
                log.warn("AUDIT: Login blocked (tenant suspended) tenantId={} userId={}", user.getTenantId(), user.getId());
                throw new LockedException("Hospital subscription is currently suspended. Contact ZAQSA Super Admin.");
            }
        }

        if (Boolean.TRUE.equals(user.getMfaEnabled())) {
            if (request.getMfaCode() == null || request.getMfaCode().isBlank()) {
                log.info("AUDIT: MFA challenge issued for userId={} tenantId={}", user.getId(), user.getTenantId());
                return LoginResponse.builder()
                        .mfaRequired(true)
                        .user(toUserDto(user))
                        .build();
            }
            if (!mfaService.verifyCode(user.getMfaSecret(), request.getMfaCode())) {
                log.warn("AUDIT: Failed MFA login userId={} tenantId={} ip={}",
                        user.getId(), user.getTenantId(), ipAddress);
                throw new BadCredentialsException("Invalid MFA code");
            }
        }

        user.setLastLoginAt(LocalDateTime.now());
        userRepository.save(user);

        String accessToken = jwtService.generateAccessToken(user);
        String rawRefreshToken = createAndStoreRefreshToken(user, request.getDeviceInfo(), ipAddress);

        log.info("AUDIT: Successful login userId={} tenantId={} branchId={} ip={}",
                user.getId(), user.getTenantId(), user.getBranchId(), ipAddress);

        return LoginResponse.builder()
                .accessToken(accessToken)
                .refreshToken(rawRefreshToken)
                .tokenType("Bearer")
                .expiresInSeconds(jwtService.getAccessTokenExpirationSeconds())
                .mfaRequired(false)
                .user(toUserDto(user))
                .build();
    }

    @Transactional
    public void logout(String accessToken, String refreshToken) {
        if (accessToken != null && !accessToken.isBlank()) {
            jwtService.blacklistToken(accessToken);
        }

        if (refreshToken != null && !refreshToken.isBlank()) {
            String tokenHash = hashToken(refreshToken);
            refreshTokenRepository.findByTokenHash(tokenHash).ifPresent(rt -> {
                if (!rt.isRevoked()) {
                    rt.setRevokedAt(LocalDateTime.now());
                    refreshTokenRepository.save(rt);
                    log.info("AUDIT: Refresh token revoked for userId={}", rt.getUser().getId());
                }
            });
        }
    }

    @Transactional
    public LoginResponse refresh(RefreshRequest request, String ipAddress) {
        String tokenHash = hashToken(request.getRefreshToken());
        RefreshToken existingToken = refreshTokenRepository.findByTokenHash(tokenHash)
                .orElseThrow(() -> new BadCredentialsException("Invalid refresh token"));

        if (existingToken.isRevoked() || existingToken.isExpired()) {
            log.warn("AUDIT: Attempted reuse of revoked/expired refresh token id={} userId={} ip={}",
                    existingToken.getId(), existingToken.getUser().getId(), ipAddress);
            throw new BadCredentialsException("Refresh token is expired or revoked");
        }

        User user = existingToken.getUser();
        validateUserStatus(user, ipAddress);

        existingToken.setRevokedAt(LocalDateTime.now());
        refreshTokenRepository.save(existingToken);

        String newAccessToken = jwtService.generateAccessToken(user);
        String newRefreshToken = createAndStoreRefreshToken(user, existingToken.getDeviceInfo(), ipAddress);

        log.info("AUDIT: Token refreshed for userId={} tenantId={} ip={}",
                user.getId(), user.getTenantId(), ipAddress);

        return LoginResponse.builder()
                .accessToken(newAccessToken)
                .refreshToken(newRefreshToken)
                .tokenType("Bearer")
                .expiresInSeconds(jwtService.getAccessTokenExpirationSeconds())
                .mfaRequired(false)
                .user(toUserDto(user))
                .build();
    }

    @Transactional
    public UserDto register(RegisterUserRequest request) {
        if (userRepository.existsByTenantIdAndUsernameAndDeletedAtIsNull(request.getTenantId(), request.getUsername())) {
            throw new IllegalArgumentException("Username already exists in this tenant");
        }
        if (request.getEmail() != null && !request.getEmail().isBlank()
                && userRepository.existsByTenantIdAndEmailAndDeletedAtIsNull(request.getTenantId(), request.getEmail())) {
            throw new IllegalArgumentException("Email already exists in this tenant");
        }

        Set<Role> roles = Set.of();
        if (request.getRoleSlugs() != null && !request.getRoleSlugs().isEmpty()) {
            roles = roleRepository.findByTenantIdAndSlugIn(request.getTenantId(), request.getRoleSlugs());
            if (roles.size() != request.getRoleSlugs().size()) {
                throw new IllegalArgumentException("One or more specified roles do not exist for tenant");
            }
        }

        User user = User.builder()
                .tenantId(request.getTenantId())
                .branchId(request.getBranchId())
                .departmentId(request.getDepartmentId())
                .employeeId(request.getEmployeeId())
                .fullName(request.getFullName())
                .email(request.getEmail())
                .phone(request.getPhone())
                .username(request.getUsername())
                .passwordHash(passwordEncoder.encode(request.getPassword()))
                .mfaEnabled(false)
                .status(User.UserStatus.ACTIVE)
                .passwordChangedAt(LocalDateTime.now())
                .roles(roles)
                .build();

        User savedUser = userRepository.save(user);
        log.info("AUDIT: Registered new userId={} username={} tenantId={}",
                savedUser.getId(), savedUser.getUsername(), savedUser.getTenantId());

        return toUserDto(savedUser);
    }

    private void validateUserStatus(User user, String ipAddress) {
        if (user.getStatus() == User.UserStatus.LOCKED) {
            log.warn("AUDIT: Login blocked (account locked) userId={} ip={}", user.getId(), ipAddress);
            throw new LockedException("User account is locked");
        }
        if (user.getStatus() != User.UserStatus.ACTIVE) {
            log.warn("AUDIT: Login blocked (status={}) userId={} ip={}", user.getStatus(), user.getId(), ipAddress);
            throw new DisabledException("User account is not active");
        }
    }

    private String createAndStoreRefreshToken(User user, String deviceInfo, String ipAddress) {
        byte[] randomBytes = new byte[48];
        SECURE_RANDOM.nextBytes(randomBytes);
        String rawToken = Base64.getUrlEncoder().withoutPadding().encodeToString(randomBytes);

        LocalDateTime expiresAt = LocalDateTime.now()
                .plusNanos(jwtService.getRefreshTokenExpirationMs() * 1_000_000L);

        RefreshToken refreshToken = RefreshToken.builder()
                .user(user)
                .tokenHash(hashToken(rawToken))
                .deviceInfo(deviceInfo)
                .ipAddress(ipAddress)
                .expiresAt(expiresAt)
                .build();

        refreshTokenRepository.save(refreshToken);
        return rawToken;
    }

    private String hashToken(String rawToken) {
        try {
            MessageDigest digest = MessageDigest.getInstance("SHA-256");
            byte[] hash = digest.digest(rawToken.getBytes(StandardCharsets.UTF_8));
            return HexFormat.of().formatHex(hash);
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException("SHA-256 algorithm unavailable", e);
        }
    }

    public UserDto toUserDto(User user) {
        Set<String> roleSlugs = user.getRoles().stream()
                .map(Role::getSlug)
                .collect(Collectors.toSet());

        SuperAdminDtos.EntitlementsDto ent = subscriptionService.getEntitlements(user.getTenantId());

        return UserDto.builder()
                .id(user.getId())
                .uuid(user.getUuid())
                .tenantId(user.getTenantId())
                .branchId(user.getBranchId())
                .departmentId(user.getDepartmentId())
                .employeeId(user.getEmployeeId())
                .fullName(user.getFullName())
                .email(user.getEmail())
                .phone(user.getPhone())
                .username(user.getUsername())
                .mfaEnabled(user.getMfaEnabled())
                .status(user.getStatus().name())
                .lastLoginAt(user.getLastLoginAt())
                .roles(roleSlugs)
                .tenantName(ent.getTenantName())
                .plan(ent.getPlanCode())
                .subscriptionStatus(ent.getSubscriptionStatus())
                .enabledFeatures(ent.getEnabledFeatures())
                .build();
    }
}
