package com.zaqsa.hospital.hr.exception;

import com.zaqsa.hospital.shared.exception.HospitalDomainException;
import org.springframework.http.HttpStatus;

public class UnauthorizedSalaryAccessException extends HospitalDomainException {
    public UnauthorizedSalaryAccessException(String message) {
        super(HttpStatus.FORBIDDEN, "Unauthorized Salary Access", "https://zaqsa.com/errors/forbidden", message, null);
    }
}
