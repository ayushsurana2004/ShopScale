package com.shopscale.inventory;

import com.shopscale.common.InsufficientStockException;
import com.shopscale.common.ResourceNotFoundException;
import com.shopscale.product.Product;
import com.shopscale.product.ProductRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class InventoryService {

    private final InventoryRepository inventoryRepository;
    private final ProductRepository productRepository;

    public InventoryService(
            InventoryRepository inventoryRepository,
            ProductRepository productRepository) {
        this.inventoryRepository = inventoryRepository;
        this.productRepository = productRepository;
    }

    @Transactional(readOnly = true)
    public InventoryResponse getByProductId(Long productId) {
        Inventory inventory = inventoryRepository.findByProductId(productId)
                .orElseThrow(() -> new ResourceNotFoundException(
                        "Inventory not found for product id: " + productId));
        return InventoryResponse.from(inventory);
    }

    @Transactional
    public InventoryResponse setStock(Long productId, SetStockRequest request) {
        Product product = productRepository.findById(productId)
                .orElseThrow(() -> new ResourceNotFoundException(
                        "Product not found with id: " + productId));

        Inventory inventory = inventoryRepository.findByProductId(productId)
                .orElseGet(() -> new Inventory(product, request.availableQuantity()));

        inventory.setAvailableQuantity(request.availableQuantity());
        Inventory saved = inventoryRepository.save(inventory);
        return InventoryResponse.from(saved);
    }

        @Transactional
    public void reserveStock(Long productId, int quantity) {
        if (quantity <= 0) {
            throw new IllegalArgumentException("Quantity to reserve must be positive");
        }
        int updatedRows = inventoryRepository.reserveStock(productId, quantity);
        if (updatedRows == 0) {
            if (!inventoryRepository.existsByProductId(productId)) {
                throw new ResourceNotFoundException("Inventory not found for product id: " + productId);
            }
            throw new InsufficientStockException("Insufficient stock for product id: " + productId);
        }
    }

    @Transactional
    public void releaseStock(Long productId, int quantity) {
        if (quantity <= 0) {
            throw new IllegalArgumentException("Quantity to release must be positive");
        }
        int updatedRows = inventoryRepository.releaseStock(productId, quantity);
        if (updatedRows == 0) {
            throw new IllegalStateException("Cannot release stock for product id: " + productId);
        }
    }

    @Transactional
    public void deductReservedStock(Long productId, int quantity) {
        if (quantity <= 0) {
            throw new IllegalArgumentException("Quantity to deduct must be positive");
        }
        int updatedRows = inventoryRepository.deductReservedStock(productId, quantity);
        if (updatedRows == 0) {
            throw new IllegalStateException("Cannot deduct reserved stock for product id: " + productId);
        }
    }
}