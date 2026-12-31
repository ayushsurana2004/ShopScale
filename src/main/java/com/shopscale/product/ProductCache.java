package com.shopscale.product;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Component;

import java.time.Duration;
import java.util.Optional;

@Component
public class ProductCache {

    private static final Logger log = LoggerFactory.getLogger(ProductCache.class);
    private static final String KEY_PREFIX = "product:";
    private static final Duration TTL = Duration.ofMinutes(5);

    private final StringRedisTemplate redisTemplate;
    private final ObjectMapper objectMapper;

    public ProductCache(StringRedisTemplate redisTemplate, ObjectMapper objectMapper) {
        this.redisTemplate = redisTemplate;
        this.objectMapper = objectMapper;
    }

    public Optional<ProductResponse> get(Long productId) {
        try {
            String json = redisTemplate.opsForValue().get(key(productId));
            if (json == null) {
                return Optional.empty();
            }
            return Optional.of(objectMapper.readValue(json, ProductResponse.class));
        } catch (Exception ex) {
            log.warn("Redis cache read failed for product {}: {}", productId, ex.getMessage());
            return Optional.empty();
        }
    }

    public void put(ProductResponse product) {
        try {
            String json = objectMapper.writeValueAsString(product);
            redisTemplate.opsForValue().set(key(product.id()), json, TTL);
        } catch (Exception ex) {
            log.warn("Redis cache write failed for product {}: {}", product.id(), ex.getMessage());
        }
    }

    public void evict(Long productId) {
        try {
            redisTemplate.delete(key(productId));
        } catch (Exception ex) {
            log.warn("Redis cache evict failed for product {}: {}", productId, ex.getMessage());
        }
    }

    private String key(Long productId) {
        return KEY_PREFIX + productId;
    }
}