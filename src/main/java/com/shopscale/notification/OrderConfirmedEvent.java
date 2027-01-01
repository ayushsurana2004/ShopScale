package com.shopscale.notification;

import java.math.BigDecimal;

public record OrderConfirmedEvent(
        Long orderId,
        String userEmail,
        BigDecimal totalAmount
) {
}