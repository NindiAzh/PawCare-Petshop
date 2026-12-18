package com.budiluhur.petshop.backend.service;

import java.math.RoundingMode;
import java.util.List;
import java.util.Locale;

import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.budiluhur.petshop.backend.dto.ProductRequest;
import com.budiluhur.petshop.backend.dto.ProductResponse;
import com.budiluhur.petshop.backend.entity.Product;
import com.budiluhur.petshop.backend.exception.ServiceException;
import com.budiluhur.petshop.backend.repository.ProductRepository;

@Service
@Transactional(readOnly = true)
public class ProductService {

    private final ProductRepository productRepository;

    public ProductService(ProductRepository productRepository) {
        this.productRepository = productRepository;
    }

    public List<ProductResponse> getAllProducts() {
        return productRepository
                .findAll(Sort.by(Sort.Direction.DESC, "id"))
                .stream()
                .map(ProductResponse::from)
                .toList();
    }

    public ProductResponse getProductById(Long id) {
        Product product = findProductOrThrow(id);

        return ProductResponse.from(product);
    }

    @Transactional
    public ProductResponse addProduct(ProductRequest request) {
        String sku = normalizeSku(request.sku());

        if (productRepository.existsBySku(sku)) {
            throw new ServiceException(
                    "SKU '" + sku + "' sudah digunakan."
            );
        }

        Product product = new Product();

        applyRequestToProduct(product, request, sku);

        Product savedProduct =
                productRepository.saveAndFlush(product);

        return ProductResponse.from(savedProduct);
    }

    @Transactional
    public ProductResponse updateProduct(
            Long id,
            ProductRequest request
    ) {
    	Product product = findProductForUpdate(id);

        String sku = normalizeSku(request.sku());

        if (productRepository.existsBySkuAndIdNot(sku, id)) {
            throw new ServiceException(
                    "SKU '" + sku + "' sudah digunakan produk lain."
            );
        }

        applyRequestToProduct(product, request, sku);

        Product savedProduct =
                productRepository.saveAndFlush(product);

        return ProductResponse.from(savedProduct);
    }

    @Transactional
    public void deleteProduct(Long id) {
        Product product = findProductForUpdate(id);

        productRepository.delete(product);
        productRepository.flush();
    }

    private Product findProductOrThrow(Long id) {
        if (id == null || id <= 0) {
            throw new ServiceException(
                    "ID produk harus lebih dari 0."
            );
        }

        return productRepository
                .findById(id)
                .orElseThrow(() -> new ServiceException(
                        "Produk dengan ID " + id + " tidak ditemukan."
                ));
    }

    private String normalizeSku(String value) {
        String sku = value.trim().toUpperCase(Locale.ROOT);

        if (sku.length() > 50) {
            throw new ServiceException(
                    "SKU maksimal 50 karakter setelah dirapikan."
            );
        }

        return sku;
    }

    private void applyRequestToProduct(
            Product product,
            ProductRequest request,
            String sku
    ) {
        product.setSku(sku);
        product.setName(request.name().trim());
        product.setCategory(request.category());
        product.setPetType(request.petType());

        product.setPrice(
                request.price().setScale(
                        2,
                        RoundingMode.UNNECESSARY
                )
        );

        product.setStock(request.stock());
        product.setDescription(
                trimOptional(request.description())
        );

        product.setImagePath(
                trimOptional(request.imagePath())
        );

        product.setActive(request.active());
    }

    private String trimOptional(String value) {
        if (value == null) {
            return null;
        }

        String result = value.trim();

        return result.isEmpty() ? null : result;
    }
    
    private Product findProductForUpdate(Long id) {
        if (id == null || id <= 0) {
            throw new ServiceException(
                "ID produk harus lebih dari 0."
            );
        }

        return productRepository.findByIdForUpdate(id)
            .orElseThrow(() -> new ServiceException(
                "Produk dengan ID " + id + " tidak ditemukan."
            ));
    }
}