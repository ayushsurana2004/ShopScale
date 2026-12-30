package com.shopscale.order;

import java.util.EnumSet;
import java.util.Set;

public enum OrderStatus {
    CREATED,
    PAYMENT_PENDING,
    CONFIRMED,
    PAYMENT_FAILED,
    SHIPPED,
    DELIVERED,
    CANCELLED,
    REFUNDED;

    public boolean canTransitionTo(OrderStatus next) {
        return allowedNextStates().contains(next);
    }

    private Set<OrderStatus> allowedNextStates() {
        return switch (this) {
            case CREATED -> EnumSet.of(PAYMENT_PENDING, CONFIRMED, CANCELLED);
            case PAYMENT_PENDING -> EnumSet.of(CONFIRMED, PAYMENT_FAILED, CANCELLED);
            case PAYMENT_FAILED -> EnumSet.of(PAYMENT_PENDING, CANCELLED);
            case CONFIRMED -> EnumSet.of(SHIPPED, CANCELLED, REFUNDED);
            case SHIPPED -> EnumSet.of(DELIVERED, REFUNDED);
            case DELIVERED -> EnumSet.of(REFUNDED);
            case CANCELLED, REFUNDED -> EnumSet.noneOf(OrderStatus.class);
        };
    }
}