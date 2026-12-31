package com.shopscale.product;

import com.shopscale.common.DuplicateResourceException;
import com.shopscale.common.ResourceNotFoundException;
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
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class ProductServiceTest {

    @Mock
    private ProductRepository productRepository;

    @Mock
    private ProductCache productCache;

    @InjectMocks
    private ProductService productService;

    @Test
    void createThrowsDuplicateWhenSkuAlreadyExists() {
        CreateProductRequest request = new CreateProductRequest(
                "Keyboard", "KB-001", "Mechanical", new BigDecimal("99.99"));
        when(productRepository.existsBySku("KB-001")).thenReturn(true);

        assertThrows(DuplicateResourceException.class, () -> productService.create(request));
        verify(productRepository, never()).save(any());
    }

    @Test
    void createSavesAndReturnsResponseWhenSkuIsUnique() {
        CreateProductRequest request = new CreateProductRequest(
                "Keyboard", "KB-001", "Mechanical", new BigDecimal("99.99"));
        when(productRepository.existsBySku("KB-001")).thenReturn(false);
        when(productRepository.save(any(Product.class)))
                .thenAnswer(invocation -> invocation.getArgument(0));

        ProductResponse response = productService.create(request);

        assertEquals("Keyboard", response.name());
        assertEquals("KB-001", response.sku());
        assertEquals(new BigDecimal("99.99"), response.price());
    }

    @Test
    void getByIdThrowsNotFoundWhenMissing() {
        when(productRepository.findById(999L)).thenReturn(Optional.empty());

        assertThrows(ResourceNotFoundException.class, () -> productService.getById(999L));
    }
}