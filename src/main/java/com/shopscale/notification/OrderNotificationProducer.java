package com.shopscale.notification;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.stereotype.Component;

@Component
public class OrderNotificationProducer {

    private static final Logger log = LoggerFactory.getLogger(OrderNotificationProducer.class);

    private final RabbitTemplate rabbitTemplate;

    public OrderNotificationProducer(RabbitTemplate rabbitTemplate) {
        this.rabbitTemplate = rabbitTemplate;
    }

    public void publishOrderConfirmed(OrderConfirmedEvent event) {
        try {
            rabbitTemplate.convertAndSend(RabbitConfig.EXCHANGE, RabbitConfig.ROUTING_KEY, event);
            log.info("Published OrderConfirmedEvent for orderId={}", event.orderId());
        } catch (Exception ex) {
            log.warn("Failed to publish OrderConfirmedEvent for orderId={}: {}",
                    event.orderId(), ex.getMessage());
        }
    }
}