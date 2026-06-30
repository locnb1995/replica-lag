package com.locnb2.replica_lag.application.controller;

import com.locnb2.replica_lag.application.dto.ApiResponse;
import com.locnb2.replica_lag.application.dto.ProductResponse;
import com.locnb2.replica_lag.domain.service.ProductService;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/**
 * Xem danh mục sản phẩm — cho mọi người dùng đã đăng nhập (CUSTOMER và ADMIN).
 * Việc sửa đổi nằm ở {@link AdminProductController} (chỉ ADMIN).
 */
@RestController
@RequestMapping("/api/products")
public class ProductController {

    private final ProductService productService;

    public ProductController(ProductService productService) {
        this.productService = productService;
    }

    /** Danh sách sản phẩm. */
    @GetMapping
    public ApiResponse<List<ProductResponse>> listProducts() {
        List<ProductResponse> products = productService.listProducts().stream()
                .map(ProductResponse::from)
                .toList();
        return ApiResponse.success(products);
    }

    /** Chi tiết một sản phẩm. */
    @GetMapping("/{productId}")
    public ApiResponse<ProductResponse> getProduct(@PathVariable String productId) {
        return ApiResponse.success(ProductResponse.from(productService.getProduct(productId)));
    }
}
