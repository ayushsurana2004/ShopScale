package com.shopscale.payment;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

public record CreatePaymentRequest(
        @NotNull(message = "Order ID is required")
        Long orderId,

        boolean simulateFailure,

        @Size(max = 255, message = "Failure reason must be at most 255 characters")
        String failureReason
) {
}