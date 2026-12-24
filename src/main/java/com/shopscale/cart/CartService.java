package com.shopscale.cart;

import com.shopscale.common.ResourceNotFoundException;
import com.shopscale.product.Product;
import com.shopscale.product.ProductRepository;
import com.shopscale.user.User;
import com.shopscale.user.UserRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class CartService {

    private final CartRepository cartRepository;
    private final ProductRepository productRepository;
    private final UserRepository userRepository;

    public CartService(
            CartRepository cartRepository,
            ProductRepository productRepository,
            UserRepository userRepository) {
        this.cartRepository = cartRepository;
        this.productRepository = productRepository;
        this.userRepository = userRepository;
    }

    @Transactional(readOnly = true)
    public CartResponse getCart(String userEmail) {
        return cartRepository.findByUserEmail(userEmail)
                .map(CartResponse::from)
                .orElseGet(CartResponse::empty);
    }

    @Transactional
    public CartResponse addItem(String userEmail, AddCartItemRequest request) {
        Product product = productRepository.findById(request.productId())
                .orElseThrow(() -> new ResourceNotFoundException(
                        "Product not found with id: " + request.productId()));

        if (!product.isActive()) {
            throw new IllegalArgumentException("Product is not available for purchase");
        }

        Cart cart = cartRepository.findByUserEmail(userEmail)
                .orElseGet(() -> createCartForUser(userEmail));

        cart.addOrIncrementItem(product, request.quantity());
        Cart saved = cartRepository.save(cart);
        return CartResponse.from(saved);
    }

    @Transactional
    public CartResponse updateItemQuantity(String userEmail, Long productId, UpdateCartItemRequest request) {
        Cart cart = cartRepository.findByUserEmail(userEmail)
                .orElseThrow(() -> new ResourceNotFoundException("Cart not found"));

        CartItem item = cart.findItemByProductId(productId)
                .orElseThrow(() -> new ResourceNotFoundException(
                        "Product not found in cart with id: " + productId));

        item.setQuantity(request.quantity());
        Cart saved = cartRepository.save(cart);
        return CartResponse.from(saved);
    }

    @Transactional
    public CartResponse removeItem(String userEmail, Long productId) {
        Cart cart = cartRepository.findByUserEmail(userEmail)
                .orElseThrow(() -> new ResourceNotFoundException("Cart not found"));

        if (!cart.removeItemByProductId(productId)) {
            throw new ResourceNotFoundException("Product not found in cart with id: " + productId);
        }

        Cart saved = cartRepository.save(cart);
        return CartResponse.from(saved);
    }

    private Cart createCartForUser(String userEmail) {
        User user = userRepository.findByEmail(userEmail)
                .orElseThrow(() -> new ResourceNotFoundException("User not found: " + userEmail));
        return new Cart(user);
    }
}