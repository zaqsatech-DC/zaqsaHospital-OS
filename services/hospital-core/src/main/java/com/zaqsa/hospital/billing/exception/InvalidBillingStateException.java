package com.zaqsa.hospital.billing.exception;

import com.zaqsa.hospital.shared.exception.HospitalDomainException;
import org.springframework.http.HttpStatus;

public class InvalidBillingStateException extends HospitalDomainException {
    public InvalidBillingStateException(String message) {
        super(HttpStatus.UNPROCESSABLE_ENTITY, "Invalid Billing State", "https://zaqsa.com/errors/invalid-billing-state", message, null);
    }
}
