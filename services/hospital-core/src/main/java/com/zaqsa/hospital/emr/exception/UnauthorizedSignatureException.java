package com.zaqsa.hospital.emr.exception;

import com.zaqsa.hospital.shared.exception.HospitalDomainException;
import org.springframework.http.HttpStatus;

public class UnauthorizedSignatureException extends HospitalDomainException {
    public UnauthorizedSignatureException(String message) {
        super(HttpStatus.FORBIDDEN, "Unauthorized Signature or Amendment", "https://zaqsa.com/errors/forbidden", message, null);
    }
}
