package com.zaqsa.hospital.billing.service;

import com.zaqsa.hospital.billing.config.TenantContext;
import com.zaqsa.hospital.billing.dto.LedgerEntry;
import com.zaqsa.hospital.billing.dto.PaymentDto;
import com.zaqsa.hospital.billing.dto.PaymentRequest;
import com.zaqsa.hospital.billing.entity.Invoice;
import com.zaqsa.hospital.billing.entity.InvoiceStatus;
import com.zaqsa.hospital.billing.entity.Payment;
import com.zaqsa.hospital.billing.entity.PaymentStatus;
import com.zaqsa.hospital.billing.exception.DuplicatePaymentException;
import com.zaqsa.hospital.billing.exception.InvalidBillingStateException;
import com.zaqsa.hospital.billing.exception.ResourceNotFoundException;
import com.zaqsa.hospital.billing.repository.InvoiceRepository;
import com.zaqsa.hospital.billing.repository.PaymentRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;

@Service
@RequiredArgsConstructor
public class PaymentService {

    private final PaymentRepository paymentRepository;
    private final InvoiceRepository invoiceRepository;

    @Transactional
    public PaymentDto collectPayment(PaymentRequest request) {
        UUID tenantId = TenantContext.getTenantId();

        if (paymentRepository.existsByTenantIdAndIdempotencyKey(tenantId, request.getIdempotencyKey())) {
            throw new DuplicatePaymentException(
                    "Duplicate payment detected for idempotencyKey=" + request.getIdempotencyKey());
        }

        Invoice invoice = invoiceRepository.findByIdAndTenantId(request.getInvoiceId(), tenantId)
                .orElseThrow(() -> new ResourceNotFoundException("Invoice not found: " + request.getInvoiceId()));

        if (invoice.getStatus() == InvoiceStatus.CANCELLED) {
            throw new InvalidBillingStateException("Cannot collect payment for a cancelled invoice");
        }
        if (invoice.getBalanceDue().compareTo(BigDecimal.ZERO) <= 0) {
            throw new InvalidBillingStateException("Invoice is already fully paid");
        }
        if (request.getAmount().compareTo(invoice.getBalanceDue()) > 0) {
            throw new InvalidBillingStateException(
                    "Payment amount (" + request.getAmount() + ") exceeds balance due (" + invoice.getBalanceDue() + ")");
        }

        Payment payment = Payment.builder()
                .tenantId(tenantId)
                .branchId(request.getBranchId())
                .invoiceId(invoice.getId())
                .patientId(invoice.getPatientId())
                .idempotencyKey(request.getIdempotencyKey())
                .amount(request.getAmount())
                .paymentMethod(request.getPaymentMethod())
                .status(PaymentStatus.COMPLETED)
                .refund(false)
                .referenceNumber(request.getReferenceNumber())
                .notes(request.getNotes())
                .receivedBy(request.getReceivedBy())
                .build();

        Payment saved = paymentRepository.save(payment);

        BigDecimal newPaid = invoice.getPaidAmount().add(request.getAmount());
        BigDecimal newBalance = invoice.getNetAmount().subtract(newPaid);
        invoice.setPaidAmount(newPaid);
        invoice.setBalanceDue(newBalance);
        invoice.setStatus(newBalance.compareTo(BigDecimal.ZERO) == 0
                ? InvoiceStatus.PAID
                : InvoiceStatus.PARTIALLY_PAID);
        invoiceRepository.save(invoice);

        return toDto(saved);
    }

    @Transactional(readOnly = true)
    public List<LedgerEntry> getLedger(LocalDateTime from, LocalDateTime to) {
        UUID tenantId = TenantContext.getTenantId();
        List<Payment> payments = (from != null && to != null)
                ? paymentRepository.findByTenantIdAndCreatedAtBetweenOrderByCreatedAtDesc(tenantId, from, to)
                : paymentRepository.findByTenantIdOrderByCreatedAtDesc(tenantId);

        return payments.stream()
                .map(p -> LedgerEntry.builder()
                        .paymentId(p.getId())
                        .invoiceId(p.getInvoiceId())
                        .patientId(p.getPatientId())
                        .entryType(p.isRefund() ? "DEBIT_REFUND" : "CREDIT")
                        .amount(p.getAmount())
                        .paymentMethod(p.getPaymentMethod())
                        .status(p.getStatus())
                        .idempotencyKey(p.getIdempotencyKey())
                        .parentPaymentId(p.getParentPaymentId())
                        .referenceNumber(p.getReferenceNumber())
                        .notes(p.getNotes())
                        .receivedBy(p.getReceivedBy())
                        .recordedAt(p.getCreatedAt())
                        .build())
                .toList();
    }

    public PaymentDto toDto(Payment payment) {
        return PaymentDto.builder()
                .id(payment.getId())
                .tenantId(payment.getTenantId())
                .branchId(payment.getBranchId())
                .invoiceId(payment.getInvoiceId())
                .patientId(payment.getPatientId())
                .idempotencyKey(payment.getIdempotencyKey())
                .amount(payment.getAmount())
                .paymentMethod(payment.getPaymentMethod())
                .status(payment.getStatus())
                .refund(payment.isRefund())
                .parentPaymentId(payment.getParentPaymentId())
                .referenceNumber(payment.getReferenceNumber())
                .notes(payment.getNotes())
                .receivedBy(payment.getReceivedBy())
                .createdAt(payment.getCreatedAt())
                .build();
    }
}
