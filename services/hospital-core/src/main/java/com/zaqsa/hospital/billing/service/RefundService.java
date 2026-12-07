package com.zaqsa.hospital.billing.service;

import com.zaqsa.hospital.billing.config.TenantContext;
import com.zaqsa.hospital.billing.dto.PaymentDto;
import com.zaqsa.hospital.billing.dto.RefundRequest;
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
import java.util.List;
import java.util.UUID;

@Service
@RequiredArgsConstructor
public class RefundService {

    private final PaymentRepository paymentRepository;
    private final InvoiceRepository invoiceRepository;
    private final PaymentService paymentService;

    /**
     * Immutable ledger rule: payments are never deleted or modified.
     * Refunds insert a new Payment record with refund=true and parentPaymentId set.
     */
    @Transactional
    public PaymentDto processRefund(UUID paymentId, RefundRequest request) {
        UUID tenantId = TenantContext.getTenantId();

        if (paymentRepository.existsByTenantIdAndIdempotencyKey(tenantId, request.getIdempotencyKey())) {
            throw new DuplicatePaymentException(
                    "Duplicate refund detected for idempotencyKey=" + request.getIdempotencyKey());
        }

        Payment original = paymentRepository.findByIdAndTenantId(paymentId, tenantId)
                .orElseThrow(() -> new ResourceNotFoundException("Payment not found: " + paymentId));

        if (original.isRefund()) {
            throw new InvalidBillingStateException("Cannot refund a refund record");
        }

        List<Payment> existingRefunds = paymentRepository.findByTenantIdAndParentPaymentId(tenantId, paymentId);
        BigDecimal alreadyRefunded = existingRefunds.stream()
                .map(Payment::getAmount)
                .reduce(BigDecimal.ZERO, BigDecimal::add);

        BigDecimal remainingRefundable = original.getAmount().subtract(alreadyRefunded);
        if (request.getRefundAmount().compareTo(remainingRefundable) > 0) {
            throw new InvalidBillingStateException(
                    "Refund amount (" + request.getRefundAmount() + ") exceeds remaining refundable amount ("
                            + remainingRefundable + ")");
        }

        Payment refundRecord = Payment.builder()
                .tenantId(tenantId)
                .branchId(original.getBranchId())
                .invoiceId(original.getInvoiceId())
                .patientId(original.getPatientId())
                .idempotencyKey(request.getIdempotencyKey())
                .amount(request.getRefundAmount())
                .paymentMethod(request.getRefundMethod())
                .status(PaymentStatus.REFUNDED)
                .refund(true)
                .parentPaymentId(original.getId())
                .referenceNumber(request.getReferenceNumber())
                .notes("REFUND: " + request.getReason())
                .receivedBy(request.getProcessedBy())
                .build();

        Payment savedRefund = paymentRepository.save(refundRecord);

        Invoice invoice = invoiceRepository.findByIdAndTenantId(original.getInvoiceId(), tenantId)
                .orElseThrow(() -> new ResourceNotFoundException("Invoice not found: " + original.getInvoiceId()));

        BigDecimal newPaid = invoice.getPaidAmount().subtract(request.getRefundAmount()).max(BigDecimal.ZERO);
        invoice.setPaidAmount(newPaid);
        invoice.setBalanceDue(invoice.getNetAmount().subtract(newPaid));
        if (newPaid.compareTo(BigDecimal.ZERO) == 0) {
            invoice.setStatus(InvoiceStatus.REFUNDED);
        } else {
            invoice.setStatus(InvoiceStatus.PARTIALLY_PAID);
        }
        invoiceRepository.save(invoice);

        return paymentService.toDto(savedRefund);
    }
}
