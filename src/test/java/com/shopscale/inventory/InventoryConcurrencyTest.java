package com.shopscale.inventory;

import com.shopscale.common.InsufficientStockException;
import com.shopscale.product.Product;
import com.shopscale.product.ProductRepository;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;

import java.math.BigDecimal;
import java.util.UUID;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.atomic.AtomicInteger;

import static org.junit.jupiter.api.Assertions.assertEquals;

@SpringBootTest
class InventoryConcurrencyTest {

    @Autowired
    private InventoryService inventoryService;

    @Autowired
    private InventoryRepository inventoryRepository;

    @Autowired
    private ProductRepository productRepository;

    @Test
    void concurrentReservationsDoNotOversellLastItem() throws InterruptedException {
        Product product = productRepository.save(new Product(
                "Limited Edition Item",
                "CONC-" + UUID.randomUUID(),
                "Concurrency test product",
                new BigDecimal("99.99")
        ));
        inventoryService.setStock(product.getId(), new SetStockRequest(1));

        int threadCount = 10;
        ExecutorService executor = Executors.newFixedThreadPool(threadCount);
        CountDownLatch readyGate = new CountDownLatch(threadCount);
        CountDownLatch startGate = new CountDownLatch(1);
        CountDownLatch doneGate = new CountDownLatch(threadCount);

        AtomicInteger successCount = new AtomicInteger(0);
        AtomicInteger insufficientCount = new AtomicInteger(0);
        AtomicInteger unexpectedErrorCount = new AtomicInteger(0);

        try {
            for (int i = 0; i < threadCount; i++) {
                executor.submit(() -> {
                    readyGate.countDown();
                    try {
                        startGate.await();
                        inventoryService.reserveStock(product.getId(), 1);
                        successCount.incrementAndGet();
                    } catch (InsufficientStockException ex) {
                        insufficientCount.incrementAndGet();
                    } catch (Exception ex) {
                        unexpectedErrorCount.incrementAndGet();
                    } finally {
                        doneGate.countDown();
                    }
                });
            }

            readyGate.await();
            startGate.countDown();
            doneGate.await();

            assertEquals(1, successCount.get(), "Exactly one thread should reserve the last item");
            assertEquals(9, insufficientCount.get(), "Nine threads should fail with InsufficientStockException");
            assertEquals(0, unexpectedErrorCount.get(), "No unexpected errors should occur");

            InventoryResponse finalState = inventoryService.getByProductId(product.getId());
            assertEquals(0, finalState.availableQuantity());
            assertEquals(1, finalState.reservedQuantity());
        } finally {
            executor.shutdownNow();
            inventoryRepository.findByProductId(product.getId()).ifPresent(inventoryRepository::delete);
            productRepository.deleteById(product.getId());
        }
    }
}