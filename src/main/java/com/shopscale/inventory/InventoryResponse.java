package com.shopscale.inventory;

import java.time.Instant;

public record InventoryResponse(
        Long productId,
        int availableQuantity,
        int reservedQuantity,
        Instant updatedAt
) {
    public static InventoryResponse from(Inventory inventory) {
        return new InventoryResponse(
                inventory.getProduct().getId(),
                inventory.getAvailableQuantity(),
                inventory.getReservedQuantity(),
                inventory.getUpdatedAt()
        );
    }
}