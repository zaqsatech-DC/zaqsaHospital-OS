package com.zaqsa.hospital.inventory.exception;

import com.zaqsa.hospital.shared.exception.HospitalDomainException;
import org.springframework.http.HttpStatus;

public class BusinessRuleViolationException extends HospitalDomainException {
    public BusinessRuleViolationException(String message) {
        super(HttpStatus.UNPROCESSABLE_ENTITY, "Business Rule Violation", "https://zaqsa.com/errors/business-rule-violation", message, null);
    }
}
