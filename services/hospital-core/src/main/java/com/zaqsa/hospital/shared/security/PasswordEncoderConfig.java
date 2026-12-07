package com.zaqsa.hospital.shared.security;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;

/**
 * Separated from SecurityConfig so services (e.g. SubscriptionService ->
 * SubscriptionEntitlementProvider -> JwtAuthenticationFilter -> SecurityConfig)
 * do not form a circular bean dependency.
 */
@Configuration
public class PasswordEncoderConfig {

    @Bean
    public PasswordEncoder passwordEncoder() {
        return new BCryptPasswordEncoder(12);
    }
}
