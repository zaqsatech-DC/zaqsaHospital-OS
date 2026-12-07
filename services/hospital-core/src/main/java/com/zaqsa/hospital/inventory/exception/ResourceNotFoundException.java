package com.zaqsa.hospital.inventory.exception;

import com.zaqsa.hospital.shared.exception.HospitalDomainException;
import org.springframework.http.HttpStatus;

public class ResourceNotFoundException extends HospitalDomainException {
    public ResourceNotFoundException(String message) {
        super(HttpStatus.NOT_FOUND, "Resource Not Found", "https://zaqsa.com/errors/resource-not-found", message, null);
    }

    public ResourceNotFoundException(String resourceName, Object id) {
        this(resourceName + " not found with id: " + id);
    }
}
