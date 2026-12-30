package com.shopscale.order;

import com.shopscale.cart.Cart;
import com.shopscale.cart.CartItem;
import com.shopscale.cart.CartRepository;
import com.shopscale.common.ResourceNotFoundException;
import com.shopscale.inventory.InventoryService;
import com.shopscale.product.Product;
import com.shopscale.user.User;
import com.shopscale.user.UserRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.util.Comparator;
import java.util.List;
import java.util.Optional;

@Service
public class OrderService {

    private final OrderRepository orderRepository;
    private final CartRepository cartRepository;
    private final UserRepository userRepository;
    private final InventoryService inventoryService;

    public OrderService(
            OrderRepository orderRepository,
            CartRepository cartRepository,
            UserRepository userRepository,
            InventoryService inventoryService) {
        this.orderRepository = orderRepository;
        this.cartRepository = cartRepository;
        this.userRepository = userRepository;
        this.inventoryService = inventoryService;
    }

    @Transactional
    public OrderResponse createOrder(String userEmail, String idempotencyKey) {
        if (idempotencyKey == null || idempotencyKey.isBlank()) {
            throw new IllegalArgumentException("Idempotency-Key header is required");
        }
        String trimmedKey = idempotencyKey.trim();

        Optional<Order> existing = orderRepository.findByUserEmailAndIdempotencyKey(userEmail, trimmedKey);
        if (existing.isPresent()) {
            return OrderResponse.from(existing.get());
        }

        Cart cart = cartRepository.findByUserEmail(userEmail)
                .orElseThrow(() -> new IllegalArgumentException("Cart is empty"));

        if (cart.getItems().isEmpty()) {
            throw new IllegalArgumentException("Cart is empty");
        }

        // Sort by productId so concurrent checkouts acquire row locks in a consistent order (prevents deadlocks)
        List<CartItem> sortedItems = cart.getItems().stream()
                .sorted(Comparator.comparing(item -> item.getProduct().getId()))
                .toList();

        BigDecimal totalAmount = BigDecimal.ZERO;
        for (CartItem cartItem : sortedItems) {
            Product product = cartItem.getProduct();
            if (!product.isActive()) {
                throw new IllegalArgumentException("Product is no longer available: " + product.getName());
            }
            inventoryService.reserveStock(product.getId(), cartItem.getQuantity());
            BigDecimal lineTotal = product.getPrice().multiply(BigDecimal.valueOf(cartItem.getQuantity()));
            totalAmount = totalAmount.add(lineTotal);
        }

        User user = userRepository.findByEmail(userEmail)
                .orElseThrow(() -> new ResourceNotFoundException("User not found: " + userEmail));

        Order order = new Order(user, trimmedKey, totalAmount);
        for (CartItem cartItem : sortedItems) {
            Product product = cartItem.getProduct();
            order.addItem(new OrderItem(
                    order,
                    product.getId(),
                    product.getName(),
                    product.getSku(),
                    product.getPrice(),
                    cartItem.getQuantity()
            ));
        }

        Order savedOrder = orderRepository.save(order);
        cart.getItems().clear();
        cartRepository.save(cart);

        return OrderResponse.from(savedOrder);
    }

    @Transactional(readOnly = true)
    public List<OrderResponse> getMyOrders(String userEmail) {
        return orderRepository.findByUserEmailOrderByCreatedAtDesc(userEmail)
                .stream()
                .map(OrderResponse::from)
                .toList();
    }

    @Transactional(readOnly = true)
    public OrderResponse getMyOrderById(String userEmail, Long orderId) {
        Order order = orderRepository.findByIdAndUserEmail(orderId, userEmail)
                .orElseThrow(() -> new ResourceNotFoundException("Order not found with id: " + orderId));
        return OrderResponse.from(order);
    }

        @Transactional
    public OrderResponse cancelOrder(String userEmail, Long orderId) {
        Order order = orderRepository.findByIdAndUserEmail(orderId, userEmail)
                .orElseThrow(() -> new ResourceNotFoundException("Order not found with id: " + orderId));

        OrderStatus previousStatus = order.getStatus();
        order.transitionTo(OrderStatus.CANCELLED);

        if (holdsReservedStock(previousStatus)) {
            releaseOrderStock(order);
        }

        return OrderResponse.from(orderRepository.save(order));
    }

    @Transactional
    public OrderResponse updateStatus(Long orderId, OrderStatus newStatus) {
        Order order = orderRepository.findWithItemsById(orderId)
                .orElseThrow(() -> new ResourceNotFoundException("Order not found with id: " + orderId));

        OrderStatus previousStatus = order.getStatus();
        order.transitionTo(newStatus);

        if (newStatus == OrderStatus.CONFIRMED && holdsReservedStock(previousStatus)) {
            deductOrderStock(order);
        } else if (newStatus == OrderStatus.CANCELLED && holdsReservedStock(previousStatus)) {
            releaseOrderStock(order);
        }

        return OrderResponse.from(orderRepository.save(order));
    }

    private boolean holdsReservedStock(OrderStatus status) {
        return status == OrderStatus.CREATED
                || status == OrderStatus.PAYMENT_PENDING
                || status == OrderStatus.PAYMENT_FAILED;
    }

    private void releaseOrderStock(Order order) {
        order.getItems().stream()
                .sorted(Comparator.comparing(OrderItem::getProductId))
                .forEach(item -> inventoryService.releaseStock(item.getProductId(), item.getQuantity()));
    }

    private void deductOrderStock(Order order) {
        order.getItems().stream()
                .sorted(Comparator.comparing(OrderItem::getProductId))
                .forEach(item -> inventoryService.deductReservedStock(item.getProductId(), item.getQuantity()));
    }
}