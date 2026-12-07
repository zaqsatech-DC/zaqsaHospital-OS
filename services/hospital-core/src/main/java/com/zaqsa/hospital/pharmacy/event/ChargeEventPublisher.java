package com.zaqsa.hospital.pharmacy.event;

import com.zaqsa.hospital.shared.config.RabbitMQConfig;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

@Slf4j
@Component
@RequiredArgsConstructor
public class ChargeEventPublisher {

    private final RabbitMQConfig.SafeRabbitPublisher rabbitPublisher;

    @Value("${pharmacy.rabbitmq.exchange:zaqsa.events}")
    private String exchangeName;

    @Value("${pharmacy.rabbitmq.routing-keys.charge-posted:charge.posted}")
    private String chargePostedRoutingKey;

    public void publishChargePosted(ChargePostedEvent event) {
        log.info("Queued charge_posted event for dispenseId={}, orderId={}, amount={}",
                event.getDispenseId(), event.getMedicationOrderId(), event.getTotalAmount());
        rabbitPublisher.publish(exchangeName, chargePostedRoutingKey, event);
    }
}
