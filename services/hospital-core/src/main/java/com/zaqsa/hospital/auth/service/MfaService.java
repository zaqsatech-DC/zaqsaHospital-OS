package com.zaqsa.hospital.auth.service;

import com.zaqsa.hospital.auth.dto.MfaSetupResponse;
import com.zaqsa.hospital.auth.entity.User;
import com.zaqsa.hospital.auth.repository.UserRepository;
import dev.samstevens.totp.code.CodeGenerator;
import dev.samstevens.totp.code.CodeVerifier;
import dev.samstevens.totp.code.DefaultCodeGenerator;
import dev.samstevens.totp.code.DefaultCodeVerifier;
import dev.samstevens.totp.code.HashingAlgorithm;
import dev.samstevens.totp.qr.QrData;
import dev.samstevens.totp.secret.DefaultSecretGenerator;
import dev.samstevens.totp.secret.SecretGenerator;
import dev.samstevens.totp.time.SystemTimeProvider;
import dev.samstevens.totp.time.TimeProvider;
import jakarta.persistence.EntityNotFoundException;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Slf4j
@Service
public class MfaService {

    private final UserRepository userRepository;
    private final SecretGenerator secretGenerator;
    private final CodeVerifier codeVerifier;
    private final String mfaIssuer;

    public MfaService(
            UserRepository userRepository,
            @Value("${mfa.issuer:ZAQSA-Hospital-OS}") String mfaIssuer) {
        this.userRepository = userRepository;
        this.mfaIssuer = mfaIssuer;
        this.secretGenerator = new DefaultSecretGenerator();

        TimeProvider timeProvider = new SystemTimeProvider();
        CodeGenerator codeGenerator = new DefaultCodeGenerator(HashingAlgorithm.SHA1);
        this.codeVerifier = new DefaultCodeVerifier(codeGenerator, timeProvider);
    }

    @Transactional
    public MfaSetupResponse setupMfa(Long userId) {
        User user = userRepository.findByIdAndDeletedAtIsNull(userId)
                .orElseThrow(() -> new EntityNotFoundException("User not found: " + userId));

        String secret = secretGenerator.generate();
        user.setMfaSecret(secret);
        userRepository.save(user);

        QrData qrData = new QrData.Builder()
                .label(user.getUsername())
                .secret(secret)
                .issuer(mfaIssuer)
                .algorithm(HashingAlgorithm.SHA1)
                .digits(6)
                .period(30)
                .build();

        log.info("AUDIT: MFA setup initiated for userId={} tenantId={}", user.getId(), user.getTenantId());

        return MfaSetupResponse.builder()
                .secret(secret)
                .qrCodeUri(qrData.getUri())
                .build();
    }

    @Transactional
    public void verifyAndEnableMfa(Long userId, String code) {
        User user = userRepository.findByIdAndDeletedAtIsNull(userId)
                .orElseThrow(() -> new EntityNotFoundException("User not found: " + userId));

        if (user.getMfaSecret() == null || user.getMfaSecret().isBlank()) {
            throw new IllegalStateException("MFA has not been initialized for this user");
        }

        if (!verifyCode(user.getMfaSecret(), code)) {
            log.warn("AUDIT: Failed MFA verification during setup for userId={}", userId);
            throw new BadCredentialsException("Invalid MFA verification code");
        }

        user.setMfaEnabled(true);
        userRepository.save(user);
        log.info("AUDIT: MFA enabled for userId={} tenantId={}", user.getId(), user.getTenantId());
    }

    public boolean verifyCode(String secret, String code) {
        if (secret == null || code == null) {
            return false;
        }
        return codeVerifier.isValidCode(secret, code.trim());
    }
}
