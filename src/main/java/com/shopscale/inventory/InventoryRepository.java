package com.shopscale.inventory;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Optional;

public interface InventoryRepository extends JpaRepository<Inventory, Long> {

    Optional<Inventory> findByProductId(Long productId);

    boolean existsByProductId(Long productId);

    @Modifying(clearAutomatically = true, flushAutomatically = true)
    @Query("""
            UPDATE Inventory i
            SET i.availableQuantity = i.availableQuantity - :quantity,
                i.reservedQuantity = i.reservedQuantity + :quantity,
                i.version = i.version + 1,
                i.updatedAt = CURRENT_TIMESTAMP
            WHERE i.product.id = :productId
              AND i.availableQuantity >= :quantity
            """)
    int reserveStock(@Param("productId") Long productId, @Param("quantity") int quantity);

    @Modifying(clearAutomatically = true, flushAutomatically = true)
    @Query("""
            UPDATE Inventory i
            SET i.availableQuantity = i.availableQuantity + :quantity,
                i.reservedQuantity = i.reservedQuantity - :quantity,
                i.version = i.version + 1,
                i.updatedAt = CURRENT_TIMESTAMP
            WHERE i.product.id = :productId
              AND i.reservedQuantity >= :quantity
            """)
    int releaseStock(@Param("productId") Long productId, @Param("quantity") int quantity);

    @Modifying(clearAutomatically = true, flushAutomatically = true)
    @Query("""
            UPDATE Inventory i
            SET i.reservedQuantity = i.reservedQuantity - :quantity,
                i.version = i.version + 1,
                i.updatedAt = CURRENT_TIMESTAMP
            WHERE i.product.id = :productId
              AND i.reservedQuantity >= :quantity
            """)
    int deductReservedStock(@Param("productId") Long productId, @Param("quantity") int quantity);
}