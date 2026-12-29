package com.shopscale.inventory;

import jakarta.validation.constraints.Min;

public record SetStockRequest(
        @Min(value = 0, message = "Available quantity cannot be negative")
        int availableQuantity
) {
}