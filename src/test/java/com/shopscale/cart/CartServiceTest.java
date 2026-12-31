package com.shopscale.cart;

import com.shopscale.product.Product;
import com.shopscale.product.ProductRepository;
import com.shopscale.user.Role;
import com.shopscale.user.User;
import com.shopscale.user.UserRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class CartServiceTest {

    @Mock
    private CartRepository cartRepository;

    @Mock
    private ProductRepository productRepository;

    @Mock
    private UserRepository userRepository;

    @InjectMocks
    private CartService cartService;

    @Test
    void addItemComputesExactServerSideSubtotalsAndTotal() {
        User user = new User("Ayush", "ayush@example.com", "hash", Role.CUSTOMER);
        Product mouse = new Product("Mouse", "MS-1", "Wireless", new BigDecimal("49.99"));
        Cart cart = new Cart(user);

        when(productRepository.findById(1L)).thenReturn(Optional.of(mouse));
        when(cartRepository.findByUserEmail("ayush@example.com")).thenReturn(Optional.of(cart));
        when(cartRepository.save(any(Cart.class))).thenAnswer(inv -> inv.getArgument(0));

        CartResponse response = cartService.addItem("ayush@example.com", new AddCartItemRequest(1L, 3));

        assertEquals(3, response.totalItems());
        assertEquals(new BigDecimal("149.97"), response.totalAmount());
    }

    @Test
    void addItemRejectsInactiveProduct() {
        Product discontinued = new Product("Old Mouse", "MS-OLD", "Discontinued", new BigDecimal("19.99"));
        discontinued.setActive(false);

        when(productRepository.findById(2L)).thenReturn(Optional.of(discontinued));

        assertThrows(IllegalArgumentException.class,
                () -> cartService.addItem("ayush@example.com", new AddCartItemRequest(2L, 1)));
    }
}