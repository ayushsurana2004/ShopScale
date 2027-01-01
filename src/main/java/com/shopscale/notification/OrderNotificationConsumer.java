package com.shopscale.notification;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.amqp.rabbit.annotation.RabbitListener;
import org.springframework.stereotype.Component;

@Component
public class OrderNotificationConsumer {

    private static final Logger log = LoggerFactory.getLogger(OrderNotificationConsumer.class);

    @RabbitListener(queues = RabbitConfig.QUEUE)
    public void handleOrderConfirmed(OrderConfirmedEvent event) {
        log.info("Sending confirmation email to {} for orderId={} (total={})",
                event.userEmail(), event.orderId(), event.totalAmount());
    }
}