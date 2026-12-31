package com.shopscale.order;

import com.shopscale.user.Role;
import com.shopscale.user.User;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

class OrderStatusTest {

    @Test
    void allowsValidLifecycleTransitions() {
        User user = new User("Ayush", "ayush@example.com", "hash", Role.CUSTOMER);
        Order order = new Order(user, "key-1", new BigDecimal("100.00"));

        order.transitionTo(OrderStatus.PAYMENT_PENDING);
        order.transitionTo(OrderStatus.CONFIRMED);
        order.transitionTo(OrderStatus.SHIPPED);
        order.transitionTo(OrderStatus.DELIVERED);

        assertEquals(OrderStatus.DELIVERED, order.getStatus());
    }

    @Test
    void rejectsInvalidTransitionFromDeliveredToCancelled() {
        User user = new User("Ayush", "ayush@example.com", "hash", Role.CUSTOMER);
        Order order = new Order(user, "key-2", new BigDecimal("100.00"));

        order.transitionTo(OrderStatus.CONFIRMED);
        order.transitionTo(OrderStatus.SHIPPED);
        order.transitionTo(OrderStatus.DELIVERED);

        assertThrows(IllegalStateException.class, () -> order.transitionTo(OrderStatus.CANCELLED));
    }

    @Test
    void rejectsTransitionOutOfCancelled() {
        User user = new User("Ayush", "ayush@example.com", "hash", Role.CUSTOMER);
        Order order = new Order(user, "key-3", new BigDecimal("50.00"));
        order.transitionTo(OrderStatus.CANCELLED);

        assertThrows(IllegalStateException.class, () -> order.transitionTo(OrderStatus.SHIPPED));
    }
}