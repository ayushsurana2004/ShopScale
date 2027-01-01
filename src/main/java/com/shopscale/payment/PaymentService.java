package com.shopscale.payment;

import com.shopscale.common.ResourceNotFoundException;
import com.shopscale.inventory.InventoryService;
import com.shopscale.order.Order;
import com.shopscale.order.OrderItem;
import com.shopscale.order.OrderRepository;
import com.shopscale.order.OrderStatus;
import com.shopscale.notification.OrderConfirmedEvent;
import com.shopscale.notification.OrderNotificationProducer;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Comparator;
import java.util.List;
import java.util.Optional;

@Service
public class PaymentService {

    private final PaymentRepository paymentRepository;
    private final OrderRepository orderRepository;
    private final InventoryService inventoryService;
    private final OrderNotificationProducer orderNotificationProducer;

    public PaymentService(
            PaymentRepository paymentRepository,
            OrderRepository orderRepository,
            InventoryService inventoryService,OrderNotificationProducer orderNotificationProducer) {
        this.paymentRepository = paymentRepository;
        this.orderRepository = orderRepository;
        this.inventoryService = inventoryService;
        this.orderNotificationProducer=orderNotificationProducer;
    }

    @Transactional
    public PaymentResponse processPayment(
            String userEmail,
            String idempotencyKey,
            CreatePaymentRequest request) {
        if (idempotencyKey == null || idempotencyKey.isBlank()) {
            throw new IllegalArgumentException("Idempotency-Key header is required");
        }
        String trimmedKey = idempotencyKey.trim();

        Order order = orderRepository.findByIdAndUserEmail(request.orderId(), userEmail)
                .orElseThrow(() -> new ResourceNotFoundException(
                        "Order not found with id: " + request.orderId()));

        Optional<Payment> existing = paymentRepository
                .findByOrderIdAndIdempotencyKey(order.getId(), trimmedKey);
        if (existing.isPresent()) {
            return PaymentResponse.from(existing.get());
        }

        order.transitionTo(OrderStatus.PAYMENT_PENDING);

        Payment payment = new Payment(order, trimmedKey, order.getTotalAmount());

        if (request.simulateFailure()) {
            String reason = (request.failureReason() != null && !request.failureReason().isBlank())
                    ? request.failureReason().trim()
                    : "Simulated payment failure";
            payment.markFailed(reason);
            order.transitionTo(OrderStatus.PAYMENT_FAILED);
        } else {
            payment.markSucceeded();
            order.transitionTo(OrderStatus.CONFIRMED);
            order.getItems().stream()
                    .sorted(Comparator.comparing(OrderItem::getProductId))
                    .forEach(item -> inventoryService.deductReservedStock(
                            item.getProductId(), item.getQuantity()));
        }

        orderRepository.save(order);
        Payment saved = paymentRepository.save(payment);
        if (!request.simulateFailure()) {
            orderNotificationProducer.publishOrderConfirmed(
                new OrderConfirmedEvent(
                    order.getId(), 
                    userEmail, 
                    order.getTotalAmount()
                )
            );
        }
        return PaymentResponse.from(saved);
    }

    @Transactional
    public PaymentResponse refundPayment(String userEmail, Long paymentId) {
        Payment payment = paymentRepository.findByIdAndOrderUserEmail(paymentId, userEmail)
                .orElseThrow(() -> new ResourceNotFoundException(
                        "Payment not found with id: " + paymentId));

        payment.markRefunded();
        Order order = payment.getOrder();
        order.transitionTo(OrderStatus.REFUNDED);

        orderRepository.save(order);
        return PaymentResponse.from(paymentRepository.save(payment));
    }

    @Transactional(readOnly = true)
    public List<PaymentResponse> getPaymentsForOrder(String userEmail, Long orderId) {
        orderRepository.findByIdAndUserEmail(orderId, userEmail)
                .orElseThrow(() -> new ResourceNotFoundException(
                        "Order not found with id: " + orderId));

        return paymentRepository.findByOrderIdOrderByCreatedAtDesc(orderId)
                .stream()
                .map(PaymentResponse::from)
                .toList();
    }
}