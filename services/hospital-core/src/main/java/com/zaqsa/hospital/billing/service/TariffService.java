package com.zaqsa.hospital.billing.service;

import com.zaqsa.hospital.billing.config.TenantContext;
import com.zaqsa.hospital.billing.entity.PayerType;
import com.zaqsa.hospital.billing.entity.Tariff;
import com.zaqsa.hospital.billing.exception.ResourceNotFoundException;
import com.zaqsa.hospital.billing.repository.TariffRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

@Service
@RequiredArgsConstructor
public class TariffService {

    private final TariffRepository tariffRepository;

    @Transactional(readOnly = true)
    public Tariff lookupPrice(String serviceCode, String category, PayerType payerType) {
        UUID tenantId = TenantContext.getTenantId();
        PayerType effectivePayer = payerType != null ? payerType : PayerType.SELF_PAY;

        Tariff tariff = tariffRepository
                .findByTenantIdAndServiceCodeAndCategoryAndPayerTypeAndActiveTrue(
                        tenantId, serviceCode, category, effectivePayer)
                .or(() -> tariffRepository.findFirstByTenantIdAndServiceCodeAndCategoryAndActiveTrue(
                        tenantId, serviceCode, category))
                .orElseThrow(() -> new ResourceNotFoundException(
                        "Active tariff not found for serviceCode=" + serviceCode + ", category=" + category));

        LocalDate today = LocalDate.now();
        if (tariff.getEffectiveFrom().isAfter(today) ||
                (tariff.getEffectiveTo() != null && tariff.getEffectiveTo().isBefore(today))) {
            throw new ResourceNotFoundException(
                    "Tariff for serviceCode=" + serviceCode + " is not effective on " + today);
        }
        return tariff;
    }

    @Transactional(readOnly = true)
    public List<Tariff> listByCategory(String category) {
        return tariffRepository.findByTenantIdAndCategoryAndActiveTrue(TenantContext.getTenantId(), category);
    }
}
