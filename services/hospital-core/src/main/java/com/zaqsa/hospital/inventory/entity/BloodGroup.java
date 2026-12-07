package com.zaqsa.hospital.inventory.entity;

import jakarta.persistence.AttributeConverter;
import jakarta.persistence.Converter;
import lombok.Getter;
import lombok.RequiredArgsConstructor;

import java.util.Arrays;

@Getter
@RequiredArgsConstructor
public enum BloodGroup {
    A_POS("A+"),
    A_NEG("A-"),
    B_POS("B+"),
    B_NEG("B-"),
    AB_POS("AB+"),
    AB_NEG("AB-"),
    O_POS("O+"),
    O_NEG("O-");

    private final String code;

    public static BloodGroup fromCode(String code) {
        if (code == null) {
            return null;
        }
        return Arrays.stream(values())
                .filter(bg -> bg.code.equalsIgnoreCase(code.trim()) || bg.name().equalsIgnoreCase(code.trim()))
                .findFirst()
                .orElseThrow(() -> new IllegalArgumentException("Unknown blood group: " + code));
    }

    @Converter(autoApply = false)
    public static class BloodGroupConverter implements AttributeConverter<BloodGroup, String> {
        @Override
        public String convertToDatabaseColumn(BloodGroup attribute) {
            return attribute == null ? null : attribute.getCode();
        }

        @Override
        public BloodGroup convertToEntityAttribute(String dbData) {
            return dbData == null ? null : BloodGroup.fromCode(dbData);
        }
    }
}
