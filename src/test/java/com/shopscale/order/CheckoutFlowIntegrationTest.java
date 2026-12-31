package com.shopscale.order;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.shopscale.cart.CartRepository;
import com.shopscale.inventory.InventoryRepository;
import com.shopscale.payment.PaymentRepository;
import com.shopscale.product.ProductRepository;
import com.shopscale.user.JwtService;
import com.shopscale.user.Role;
import com.shopscale.user.User;
import com.shopscale.user.UserRepository;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
class CheckoutFlowIntegrationTest {

    @Autowired private MockMvc mockMvc;
    @Autowired private ObjectMapper objectMapper;
    @Autowired private UserRepository userRepository;
    @Autowired private PasswordEncoder passwordEncoder;
    @Autowired private JwtService jwtService;
    @Autowired private ProductRepository productRepository;
    @Autowired private InventoryRepository inventoryRepository;
    @Autowired private CartRepository cartRepository;
    @Autowired private OrderRepository orderRepository;
    @Autowired private PaymentRepository paymentRepository;

    @Test
    void fullCheckoutFlowWithRbacIdempotencyPaymentFailureAndStateGuards() throws Exception {
        String suffix = UUID.randomUUID().toString().substring(0, 8);
        User admin = userRepository.save(new User(
                "Admin", "admin-" + suffix + "@test.com", passwordEncoder.encode("pass1234"), Role.ADMIN));
        User customer = userRepository.save(new User(
                "Customer", "cust-" + suffix + "@test.com", passwordEncoder.encode("pass1234"), Role.CUSTOMER));

        String adminToken = jwtService.generateToken(admin);
        String customerToken = jwtService.generateToken(customer);

        Long productId = null;
        Long orderId = null;

        try {
            // 1. RBAC checks
            mockMvc.perform(get("/api/cart"))
                    .andExpect(status().isUnauthorized());

            mockMvc.perform(post("/api/products")
                            .header("Authorization", "Bearer " + customerToken)
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("""
                                    {"name":"Test Item","sku":"SKU-%s","price":50.00}
                                    """.formatted(suffix)))
                    .andExpect(status().isForbidden());

            // 2. Admin creates product & sets stock = 5
            MvcResult productResult = mockMvc.perform(post("/api/products")
                            .header("Authorization", "Bearer " + adminToken)
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("""
                                    {"name":"Test Item","sku":"SKU-%s","price":50.00}
                                    """.formatted(suffix)))
                    .andExpect(status().isCreated())
                    .andReturn();
            productId = objectMapper.readTree(productResult.getResponse().getContentAsString()).get("id").asLong();

            mockMvc.perform(put("/api/inventory/" + productId)
                            .header("Authorization", "Bearer " + adminToken)
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("{\"availableQuantity\":5}"))
                    .andExpect(status().isOk());

            // 3. Customer adds 2 to cart & places order twice with same Idempotency-Key
            mockMvc.perform(post("/api/cart/items")
                            .header("Authorization", "Bearer " + customerToken)
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("{\"productId\":" + productId + ",\"quantity\":2}"))
                    .andExpect(status().isOk());

            String orderKey = "ord-" + suffix;
            MvcResult firstOrder = mockMvc.perform(post("/api/orders")
                            .header("Authorization", "Bearer " + customerToken)
                            .header("Idempotency-Key", orderKey))
                    .andExpect(status().isCreated())
                    .andExpect(jsonPath("$.totalAmount").value(100.00))
                    .andReturn();
            orderId = objectMapper.readTree(firstOrder.getResponse().getContentAsString()).get("id").asLong();

            MvcResult retryOrder = mockMvc.perform(post("/api/orders")
                            .header("Authorization", "Bearer " + customerToken)
                            .header("Idempotency-Key", orderKey))
                    .andExpect(status().isCreated())
                    .andReturn();
            JsonNode retryJson = objectMapper.readTree(retryOrder.getResponse().getContentAsString());
            assertEquals(orderId, retryJson.get("id").asLong());

            mockMvc.perform(get("/api/inventory/" + productId))
                    .andExpect(jsonPath("$.availableQuantity").value(3))
                    .andExpect(jsonPath("$.reservedQuantity").value(2));

            // 4. Simulated payment failure -> then retry with new key -> success
            mockMvc.perform(post("/api/payments")
                            .header("Authorization", "Bearer " + customerToken)
                            .header("Idempotency-Key", "pay-fail-" + suffix)
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("{\"orderId\":" + orderId + ",\"simulateFailure\":true}"))
                    .andExpect(status().isCreated())
                    .andExpect(jsonPath("$.status").value("FAILED"));

            mockMvc.perform(post("/api/payments")
                            .header("Authorization", "Bearer " + customerToken)
                            .header("Idempotency-Key", "pay-ok-" + suffix)
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("{\"orderId\":" + orderId + ",\"simulateFailure\":false}"))
                    .andExpect(status().isCreated())
                    .andExpect(jsonPath("$.status").value("SUCCEEDED"));

            mockMvc.perform(get("/api/inventory/" + productId))
                    .andExpect(jsonPath("$.availableQuantity").value(3))
                    .andExpect(jsonPath("$.reservedQuantity").value(0));

            // 5. Admin ships & delivers -> customer cancel must fail with 409 Conflict
            mockMvc.perform(patch("/api/orders/" + orderId + "/status")
                            .header("Authorization", "Bearer " + adminToken)
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("{\"status\":\"SHIPPED\"}"))
                    .andExpect(status().isOk());

            mockMvc.perform(patch("/api/orders/" + orderId + "/status")
                            .header("Authorization", "Bearer " + adminToken)
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("{\"status\":\"DELIVERED\"}"))
                    .andExpect(status().isOk());

            mockMvc.perform(post("/api/orders/" + orderId + "/cancel")
                            .header("Authorization", "Bearer " + customerToken))
                    .andExpect(status().isConflict());
        } finally {
            if (orderId != null) {
                paymentRepository.deleteAll(paymentRepository.findByOrderIdOrderByCreatedAtDesc(orderId));
                orderRepository.deleteById(orderId);
            }
            cartRepository.findByUserEmail(customer.getEmail()).ifPresent(cartRepository::delete);
            if (productId != null) {
                inventoryRepository.findByProductId(productId).ifPresent(inventoryRepository::delete);
                productRepository.deleteById(productId);
            }
            userRepository.deleteById(customer.getId());
            userRepository.deleteById(admin.getId());
        }
    }
}