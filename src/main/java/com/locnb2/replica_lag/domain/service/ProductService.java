package com.locnb2.replica_lag.domain.service;

import com.locnb2.replica_lag.domain.exception.BusinessException;
import com.locnb2.replica_lag.infras.constant.ErrorCode;
import com.locnb2.replica_lag.infras.constant.ValidationPattern;
import com.locnb2.replica_lag.infras.entity.ProductEntity;
import com.locnb2.replica_lag.infras.repository.ProductRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.util.List;

/**
 * Nghiệp vụ sản phẩm.
 * - Đọc (danh mục, chi tiết): mọi người dùng đã đăng nhập; chạy readOnly -> đọc từ replica.
 * - Ghi (tạo/sửa/xoá): chỉ ADMIN (chặn ở SecurityConfig theo /api/admin/**); ghi vào primary.
 */
@Service
public class ProductService {

    private final ProductRepository productRepository;

    public ProductService(ProductRepository productRepository) {
        this.productRepository = productRepository;
    }

    @Transactional(readOnly = true)
    public List<ProductEntity> listProducts() {
        return productRepository.findAll();
    }

    @Transactional(readOnly = true)
    public ProductEntity getProduct(String productId) {
        return productRepository.findById(productId)
                .orElseThrow(() -> new BusinessException(ErrorCode.PRODUCT_NOT_FOUND));
    }

    @Transactional
    public ProductEntity createProduct(String productId, String name, BigDecimal price, Integer stock) {
        if (isBlank(productId)) {
            throw new BusinessException(ErrorCode.INVALID_PRODUCT_ID);
        }
        if (!productId.matches(ValidationPattern.ID)) {
            throw new BusinessException(ErrorCode.INVALID_PRODUCT_ID);
        }
        if (isBlank(name)) {
            throw new BusinessException(ErrorCode.INVALID_PRODUCT_NAME);
        }
        if (price == null || price.compareTo(BigDecimal.ZERO) <= 0) {
            throw new BusinessException(ErrorCode.INVALID_PRODUCT_PRICE);
        }
        if (stock == null || stock < 0) {
            throw new BusinessException(ErrorCode.INVALID_PRODUCT_STOCK);
        }
        if (productRepository.existsById(productId)) {
            throw new BusinessException(ErrorCode.PRODUCT_ALREADY_EXISTS);
        }

        return productRepository.save(new ProductEntity(productId, name.trim(), price, stock));
    }

    /** Cập nhật một phần: chỉ thay đổi các trường khác null trong request. */
    @Transactional
    public ProductEntity updateProduct(String productId, String name, BigDecimal price, Integer stock) {
        ProductEntity product = productRepository.findById(productId)
                .orElseThrow(() -> new BusinessException(ErrorCode.PRODUCT_NOT_FOUND));

        if (name != null) {
            if (name.isBlank()) {
                throw new BusinessException(ErrorCode.INVALID_PRODUCT_NAME);
            }
            product.setName(name.trim());
        }
        if (price != null) {
            if (price.compareTo(BigDecimal.ZERO) <= 0) {
                throw new BusinessException(ErrorCode.INVALID_PRODUCT_PRICE);
            }
            product.setPrice(price);
        }
        if (stock != null) {
            if (stock < 0) {
                throw new BusinessException(ErrorCode.INVALID_PRODUCT_STOCK);
            }
            product.setStock(stock);
        }
        return productRepository.save(product);
    }

    @Transactional
    public void deleteProduct(String productId) {
        if (!productRepository.existsById(productId)) {
            throw new BusinessException(ErrorCode.PRODUCT_NOT_FOUND);
        }
        productRepository.deleteById(productId);
    }

    private boolean isBlank(String s) {
        return s == null || s.isBlank();
    }
}
