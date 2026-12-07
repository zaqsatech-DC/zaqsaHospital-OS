package com.zaqsa.hospital.billing.service;

import com.zaqsa.hospital.billing.config.TenantContext;
import com.zaqsa.hospital.billing.dto.ChargeDto;
import com.zaqsa.hospital.billing.dto.PostChargeRequest;
import com.zaqsa.hospital.billing.entity.EncounterCharge;
import com.zaqsa.hospital.billing.entity.Tariff;
import com.zaqsa.hospital.billing.exception.InsufficientAuthorizationException;
import com.zaqsa.hospital.billing.repository.EncounterChargeRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.List;
import java.util.UUID;

@Service
@RequiredArgsConstructor
public class ChargeService {

    private final TariffService tariffService;
    private final EncounterChargeRepository chargeRepository;

    @Value("${billing.discount.cashier-max-percent:5.0}")
    private BigDecimal cashierMaxPercent;

    @Value("${billing.discount.supervisor-max-percent:15.0}")
    private BigDecimal supervisorMaxPercent;

    @Value("${billing.discount.manager-max-percent:100.0}")
    private BigDecimal managerMaxPercent;

    @Transactional
    public ChargeDto postCharge(PostChargeRequest request) {
        UUID tenantId = TenantContext.getTenantId();
        Tariff tariff = tariffService.lookupPrice(
                request.getServiceCode(), request.getCategory(), request.getPayerType());

        BigDecimal discountPercent = request.getDiscountPercent() != null
                ? request.getDiscountPercent()
                : BigDecimal.ZERO;

        validateDiscountApproval(discountPercent, request.getDiscountApprovedBy());

        BigDecimal gross = tariff.getBasePrice()
                .multiply(BigDecimal.valueOf(request.getQuantity()))
                .setScale(2, RoundingMode.HALF_UP);

        BigDecimal discountAmount = gross
                .multiply(discountPercent)
                .divide(BigDecimal.valueOf(100), 2, RoundingMode.HALF_UP);

        BigDecimal taxable = gross.subtract(discountAmount);
        BigDecimal taxAmount = taxable
                .multiply(tariff.getTaxPercent())
                .divide(BigDecimal.valueOf(100), 2, RoundingMode.HALF_UP);

        BigDecimal netAmount = taxable.add(taxAmount).setScale(2, RoundingMode.HALF_UP);

        EncounterCharge charge = EncounterCharge.builder()
                .tenantId(tenantId)
                .branchId(request.getBranchId())
                .encounterId(request.getEncounterId())
                .patientId(request.getPatientId())
                .serviceCode(tariff.getServiceCode())
                .serviceName(tariff.getServiceName())
                .category(tariff.getCategory())
                .quantity(request.getQuantity())
                .unitPrice(tariff.getBasePrice())
                .discountPercent(discountPercent)
                .discountAmount(discountAmount)
                .discountApprovedBy(request.getDiscountApprovedBy())
                .discountReason(request.getDiscountReason())
                .taxAmount(taxAmount)
                .netAmount(netAmount)
                .billed(false)
                .postedBy(request.getPostedBy())
                .build();

        EncounterCharge saved = chargeRepository.save(charge);
        return toDto(saved);
    }

    @Transactional(readOnly = true)
    public List<ChargeDto> getChargesForEncounter(UUID encounterId) {
        UUID tenantId = TenantContext.getTenantId();
        return chargeRepository.findByTenantIdAndEncounterIdOrderByCreatedAtAsc(tenantId, encounterId)
                .stream()
                .map(this::toDto)
                .toList();
    }

    private void validateDiscountApproval(BigDecimal discountPercent, UUID approvedBy) {
        if (discountPercent.compareTo(BigDecimal.ZERO) <= 0) {
            return;
        }
        String role = TenantContext.getUserRole();
        BigDecimal allowedMax = switch (role != null ? role : "CASHIER") {
            case "BILLING_MANAGER", "ADMIN", "HOSPITAL_DIRECTOR" -> managerMaxPercent;
            case "BILLING_SUPERVISOR" -> supervisorMaxPercent;
            default -> cashierMaxPercent;
        };

        if (discountPercent.compareTo(allowedMax) > 0) {
            throw new InsufficientAuthorizationException(
                    "Discount of " + discountPercent + "% exceeds role limit (" + allowedMax
                            + "%). Manager approval required.");
        }

        if (discountPercent.compareTo(cashierMaxPercent) > 0 && approvedBy == null) {
            throw new InsufficientAuthorizationException(
                    "Discounts above " + cashierMaxPercent + "% require discountApprovedBy.");
        }
    }

    public ChargeDto toDto(EncounterCharge charge) {
        return ChargeDto.builder()
                .id(charge.getId())
                .encounterId(charge.getEncounterId())
                .patientId(charge.getPatientId())
                .invoiceId(charge.getInvoiceId())
                .serviceCode(charge.getServiceCode())
                .serviceName(charge.getServiceName())
                .category(charge.getCategory())
                .quantity(charge.getQuantity())
                .unitPrice(charge.getUnitPrice())
                .discountPercent(charge.getDiscountPercent())
                .discountAmount(charge.getDiscountAmount())
                .discountApprovedBy(charge.getDiscountApprovedBy())
                .discountReason(charge.getDiscountReason())
                .taxAmount(charge.getTaxAmount())
                .netAmount(charge.getNetAmount())
                .billed(charge.isBilled())
                .createdAt(charge.getCreatedAt())
                .build();
    }
}
