package com.zaqsa.hospital.billing.service;

import com.zaqsa.hospital.billing.config.TenantContext;
import com.zaqsa.hospital.billing.dto.ChargeDto;
import com.zaqsa.hospital.billing.dto.GenerateInvoiceRequest;
import com.zaqsa.hospital.billing.dto.InvoiceDto;
import com.zaqsa.hospital.billing.entity.EncounterCharge;
import com.zaqsa.hospital.billing.entity.Invoice;
import com.zaqsa.hospital.billing.entity.InvoiceStatus;
import com.zaqsa.hospital.billing.event.BillingEventPublisher;
import com.zaqsa.hospital.billing.exception.InvalidBillingStateException;
import com.zaqsa.hospital.billing.exception.ResourceNotFoundException;
import com.zaqsa.hospital.billing.repository.EncounterChargeRepository;
import com.zaqsa.hospital.billing.repository.InvoiceRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.UUID;

@Service
@RequiredArgsConstructor
public class InvoiceService {

    private final InvoiceRepository invoiceRepository;
    private final EncounterChargeRepository chargeRepository;
    private final ChargeService chargeService;
    private final BillingEventPublisher eventPublisher;

    @Transactional
    public InvoiceDto generateInvoice(GenerateInvoiceRequest request) {
        UUID tenantId = TenantContext.getTenantId();
        List<EncounterCharge> charges = chargeRepository
                .findByTenantIdAndEncounterIdAndBilledFalse(tenantId, request.getEncounterId());

        if (request.getChargeIds() != null && !request.getChargeIds().isEmpty()) {
            charges = charges.stream()
                    .filter(c -> request.getChargeIds().contains(c.getId()))
                    .toList();
        }

        if (charges.isEmpty()) {
            throw new InvalidBillingStateException(
                    "No unbilled charges found for encounterId=" + request.getEncounterId());
        }

        BigDecimal grossAmount = BigDecimal.ZERO;
        BigDecimal discountAmount = BigDecimal.ZERO;
        BigDecimal taxAmount = BigDecimal.ZERO;
        BigDecimal netAmount = BigDecimal.ZERO;

        for (EncounterCharge c : charges) {
            grossAmount = grossAmount.add(c.getUnitPrice().multiply(BigDecimal.valueOf(c.getQuantity())));
            discountAmount = discountAmount.add(c.getDiscountAmount());
            taxAmount = taxAmount.add(c.getTaxAmount());
            netAmount = netAmount.add(c.getNetAmount());
        }

        String invoiceNumber = "INV-" + LocalDateTime.now().format(DateTimeFormatter.ofPattern("yyyyMMdd"))
                + "-" + UUID.randomUUID().toString().substring(0, 8).toUpperCase();

        Invoice invoice = Invoice.builder()
                .tenantId(tenantId)
                .branchId(request.getBranchId())
                .invoiceNumber(invoiceNumber)
                .encounterId(request.getEncounterId())
                .patientId(request.getPatientId())
                .invoiceType(request.getInvoiceType())
                .status(InvoiceStatus.ISSUED)
                .payerType(request.getPayerType())
                .grossAmount(grossAmount)
                .discountAmount(discountAmount)
                .taxAmount(taxAmount)
                .netAmount(netAmount)
                .paidAmount(BigDecimal.ZERO)
                .balanceDue(netAmount)
                .currency("INR")
                .clinicalClosed(false)
                .financialClosed(false)
                .issuedAt(LocalDateTime.now())
                .dueAt(request.getDueAt())
                .createdBy(request.getCreatedBy())
                .build();

        Invoice saved = invoiceRepository.save(invoice);

        for (EncounterCharge c : charges) {
            c.setBilled(true);
            c.setInvoiceId(saved.getId());
        }
        chargeRepository.saveAll(charges);

        eventPublisher.publishInvoiceIssued(saved);
        return toDto(saved, charges);
    }

    @Transactional(readOnly = true)
    public InvoiceDto getInvoice(UUID invoiceId) {
        UUID tenantId = TenantContext.getTenantId();
        Invoice invoice = invoiceRepository.findByIdAndTenantId(invoiceId, tenantId)
                .orElseThrow(() -> new ResourceNotFoundException("Invoice not found: " + invoiceId));
        List<EncounterCharge> charges = chargeRepository.findByTenantIdAndInvoiceId(tenantId, invoiceId);
        return toDto(invoice, charges);
    }

    @Transactional
    public InvoiceDto cancelInvoice(UUID invoiceId, String reason) {
        UUID tenantId = TenantContext.getTenantId();
        Invoice invoice = invoiceRepository.findByIdAndTenantId(invoiceId, tenantId)
                .orElseThrow(() -> new ResourceNotFoundException("Invoice not found: " + invoiceId));

        // Idempotent cancellation
        if (invoice.getStatus() == InvoiceStatus.CANCELLED) {
            List<EncounterCharge> charges = chargeRepository.findByTenantIdAndInvoiceId(tenantId, invoiceId);
            return toDto(invoice, charges);
        }

        if (invoice.getPaidAmount().compareTo(BigDecimal.ZERO) > 0) {
            throw new InvalidBillingStateException(
                    "Cannot cancel invoice with recorded payments. Issue a refund first.");
        }

        invoice.setStatus(InvoiceStatus.CANCELLED);
        invoice.setCancelledAt(LocalDateTime.now());
        invoice.setCancellationReason(reason);
        invoice.setBalanceDue(BigDecimal.ZERO);

        List<EncounterCharge> charges = chargeRepository.findByTenantIdAndInvoiceId(tenantId, invoiceId);
        for (EncounterCharge c : charges) {
            c.setBilled(false);
            c.setInvoiceId(null);
        }
        chargeRepository.saveAll(charges);

        Invoice saved = invoiceRepository.save(invoice);
        return toDto(saved, List.of());
    }

    @Transactional
    public InvoiceDto closeFinancially(UUID invoiceId) {
        UUID tenantId = TenantContext.getTenantId();
        Invoice invoice = invoiceRepository.findByIdAndTenantId(invoiceId, tenantId)
                .orElseThrow(() -> new ResourceNotFoundException("Invoice not found: " + invoiceId));

        if (invoice.getBalanceDue().compareTo(BigDecimal.ZERO) > 0) {
            throw new InvalidBillingStateException(
                    "Cannot financially close invoice with outstanding balance: " + invoice.getBalanceDue());
        }
        invoice.setFinancialClosed(true);
        invoice.setStatus(InvoiceStatus.FINANCIALLY_CLOSED);
        Invoice saved = invoiceRepository.save(invoice);
        List<EncounterCharge> charges = chargeRepository.findByTenantIdAndInvoiceId(tenantId, invoiceId);
        return toDto(saved, charges);
    }

    private InvoiceDto toDto(Invoice invoice, List<EncounterCharge> charges) {
        List<ChargeDto> chargeDtos = charges.stream()
                .map(chargeService::toDto)
                .toList();

        return InvoiceDto.builder()
                .id(invoice.getId())
                .tenantId(invoice.getTenantId())
                .branchId(invoice.getBranchId())
                .invoiceNumber(invoice.getInvoiceNumber())
                .encounterId(invoice.getEncounterId())
                .patientId(invoice.getPatientId())
                .invoiceType(invoice.getInvoiceType())
                .status(invoice.getStatus())
                .payerType(invoice.getPayerType())
                .grossAmount(invoice.getGrossAmount())
                .discountAmount(invoice.getDiscountAmount())
                .taxAmount(invoice.getTaxAmount())
                .netAmount(invoice.getNetAmount())
                .paidAmount(invoice.getPaidAmount())
                .balanceDue(invoice.getBalanceDue())
                .currency(invoice.getCurrency())
                .clinicalClosed(invoice.isClinicalClosed())
                .financialClosed(invoice.isFinancialClosed())
                .issuedAt(invoice.getIssuedAt())
                .dueAt(invoice.getDueAt())
                .cancelledAt(invoice.getCancelledAt())
                .cancellationReason(invoice.getCancellationReason())
                .charges(chargeDtos)
                .build();
    }
}
