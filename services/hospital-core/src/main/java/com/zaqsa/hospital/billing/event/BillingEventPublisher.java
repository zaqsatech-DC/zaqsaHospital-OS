package com.zaqsa.hospital.billing.event;

import com.zaqsa.hospital.billing.entity.Invoice;
import com.zaqsa.hospital.shared.config.RabbitMQConfig;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

@Slf4j
@Component
@RequiredArgsConstructor
public class BillingEventPublisher {

    private final RabbitMQConfig.SafeRabbitPublisher rabbitPublisher;

    @Value("${billing.rabbitmq.exchange:zaqsa.billing.exchange}")
    private String exchange;

    @Value("${billing.rabbitmq.invoice-issued-routing-key:billing.invoice.issued}")
    private String invoiceIssuedRoutingKey;

    public void publishInvoiceIssued(Invoice invoice) {
        InvoiceIssuedEvent event = InvoiceIssuedEvent.builder()
                .invoiceId(invoice.getId())
                .tenantId(invoice.getTenantId())
                .branchId(invoice.getBranchId())
                .invoiceNumber(invoice.getInvoiceNumber())
                .encounterId(invoice.getEncounterId())
                .patientId(invoice.getPatientId())
                .invoiceType(invoice.getInvoiceType())
                .payerType(invoice.getPayerType())
                .netAmount(invoice.getNetAmount())
                .currency(invoice.getCurrency())
                .issuedAt(invoice.getIssuedAt())
                .build();

        rabbitPublisher.publish(exchange, invoiceIssuedRoutingKey, event);
        log.info("Queued billing.invoice.issued event for invoiceId={} tenantId={}",
                invoice.getId(), invoice.getTenantId());
    }
}
