package com.zaqsa.hospital.shared.exception;

import lombok.Getter;
import org.springframework.http.HttpStatus;

import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * Base exception for all domain modules in ZAQSA Hospital OS.
 * Maps cleanly to RFC 7807 ProblemDetail responses without duplicate handler methods.
 */
@Getter
public class HospitalDomainException extends RuntimeException {

    private final HttpStatus status;
    private final String title;
    private final String errorType;
    private final Map<String, Object> properties;

    public HospitalDomainException(HttpStatus status, String title, String message) {
        this(status, title, null, message, null);
    }

    public HospitalDomainException(
            HttpStatus status,
            String title,
            String errorType,
            String message,
            Map<String, Object> properties) {
        super(message);
        this.status = status;
        this.title = title;
        this.errorType = errorType;
        this.properties = properties == null
                ? Collections.emptyMap()
                : Collections.unmodifiableMap(new LinkedHashMap<>(properties));
    }
}
