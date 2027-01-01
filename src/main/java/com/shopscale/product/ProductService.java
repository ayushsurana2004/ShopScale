package com.shopscale.product;

import com.shopscale.common.DuplicateResourceException;
import com.shopscale.common.ResourceNotFoundException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;

@Service
public class ProductService {

    private final ProductRepository productRepository;
    private final ProductCache productCache;

    public ProductService(ProductRepository productRepository, ProductCache productCache) {
        this.productRepository = productRepository;
        this.productCache = productCache;
    }

    @Transactional
    public ProductResponse create(CreateProductRequest request) {
        if (productRepository.existsBySku(request.sku())) {
            throw new DuplicateResourceException("Product with SKU '" + request.sku() + "' already exists");
        }

        Product product = new Product(
                request.name(),
                request.sku(),
                request.description(),
                request.price()
        );
        Product saved = productRepository.save(product);
        return ProductResponse.from(saved);
    }

      @Transactional(readOnly = true)
    public Page<ProductResponse> getAllActive(Pageable pageable) {
        return productRepository.findByActiveTrue(pageable)
              .map(ProductResponse::from);
  }

    @Transactional(readOnly = true)
    public ProductResponse getById(Long id) {
        return productCache.get(id)
                .orElseGet(() -> {
                    Product product = productRepository.findById(id)
                            .orElseThrow(() -> new ResourceNotFoundException("Product not found with id: " + id));
                    ProductResponse response = ProductResponse.from(product);
                    productCache.put(response);
                    return response;
                });
    }

    @Transactional
    public ProductResponse update(Long id, UpdateProductRequest request) {
        Product product = productRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Product not found with id: " + id));

        product.setName(request.name());
        product.setDescription(request.description());
        product.setPrice(request.price());
        product.setActive(request.active());

        Product updated = productRepository.save(product);
        productCache.evict(id);
        return ProductResponse.from(updated);
    }

    @Transactional
    public void delete(Long id) {
        Product product = productRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Product not found with id: " + id));
        productRepository.delete(product);
        productCache.evict(id);
    }
}