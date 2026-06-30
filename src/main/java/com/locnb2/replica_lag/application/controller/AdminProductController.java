package com.locnb2.replica_lag.application.controller;

import com.locnb2.replica_lag.application.dto.ApiResponse;
import com.locnb2.replica_lag.application.dto.CreateProductRequest;
import com.locnb2.replica_lag.application.dto.ProductResponse;
import com.locnb2.replica_lag.application.dto.UpdateProductRequest;
import com.locnb2.replica_lag.domain.service.ProductService;
import com.locnb2.replica_lag.infras.entity.ProductEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * Quản lý sản phẩm — CHỈ ADMIN (đường dẫn /api/admin/** được bảo vệ ở SecurityConfig).
 */
@RestController
@RequestMapping("/api/admin/products")
public class AdminProductController {

    private final ProductService productService;

    public AdminProductController(ProductService productService) {
        this.productService = productService;
    }

    /** Tạo sản phẩm mới. */
    @PostMapping
    public ApiResponse<ProductResponse> createProduct(@RequestBody CreateProductRequest request) {
        ProductEntity created = productService.createProduct(
                request.productId(), request.name(), request.price(), request.stock());
        return ApiResponse.success(ProductResponse.from(created));
    }

    /** Cập nhật sản phẩm (chỉ các trường khác null được áp dụng). */
    @PutMapping("/{productId}")
    public ApiResponse<ProductResponse> updateProduct(@PathVariable String productId,
                                                      @RequestBody UpdateProductRequest request) {
        ProductEntity updated = productService.updateProduct(
                productId, request.name(), request.price(), request.stock());
        return ApiResponse.success(ProductResponse.from(updated));
    }

    /** Xoá sản phẩm. */
    @DeleteMapping("/{productId}")
    public ApiResponse<Void> deleteProduct(@PathVariable String productId) {
        productService.deleteProduct(productId);
        return ApiResponse.success();
    }
}
