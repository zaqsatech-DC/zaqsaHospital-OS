package com.zaqsa.billing.event;

import com.zaqsa.billing.entity.Invoice;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

@Slf4j
@Component
@RequiredArgsConstructor
public class BillingEventPublisher {

    private final RabbitTemplate rabbitTemplate;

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

        rabbitTemplate.convertAndSend(exchange, invoiceIssuedRoutingKey, event);
        log.info("Published billing.invoice.issued event for invoiceId={} tenantId={}",
                invoice.getId(), invoice.getTenantId());
    }
}
