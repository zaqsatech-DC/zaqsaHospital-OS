package com.zaqsa.hospital.shared.exception;

import org.springframework.http.HttpStatus;

public class BusinessRuleViolationException extends HospitalDomainException {

    public BusinessRuleViolationException(String message) {
        this("Business Rule Violation", "https://zaqsa.com/errors/business-rule-violation", message);
    }

    public BusinessRuleViolationException(String title, String errorType, String message) {
        super(HttpStatus.UNPROCESSABLE_ENTITY, title, errorType, message, null);
    }
}
