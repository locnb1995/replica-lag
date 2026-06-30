package com.locnb2.replica_lag.infras.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

import java.math.BigDecimal;

/**
 * Sản phẩm trong danh mục. Chỉ ADMIN được tạo/sửa/xoá; mọi người dùng đăng nhập đều xem được.
 * {@code stock} được trừ nguyên tử khi đặt hàng (xem {@code ProductRepository.decreaseStock}) để chống bán quá.
 */
@Entity
@Table(name = "products")
public class ProductEntity {

    @Id
    @Column(name = "product_id", length = 100, nullable = false)
    private String productId;

    @Column(name = "name", length = 200, nullable = false)
    private String name;

    @Column(name = "price", precision = 15, scale = 0, nullable = false)
    private BigDecimal price;

    /** Số lượng tồn kho. Giảm khi đặt hàng, tăng lại khi huỷ. */
    @Column(name = "stock", nullable = false)
    private int stock;

    public ProductEntity() {
    }

    public ProductEntity(String productId, String name, BigDecimal price, int stock) {
        this.productId = productId;
        this.name = name;
        this.price = price;
        this.stock = stock;
    }

    public String getProductId() {
        return productId;
    }

    public void setProductId(String productId) {
        this.productId = productId;
    }

    public String getName() {
        return name;
    }

    public void setName(String name) {
        this.name = name;
    }

    public BigDecimal getPrice() {
        return price;
    }

    public void setPrice(BigDecimal price) {
        this.price = price;
    }

    public int getStock() {
        return stock;
    }

    public void setStock(int stock) {
        this.stock = stock;
    }
}
