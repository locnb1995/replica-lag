package com.locnb2.replica_lag.infras.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

/**
 * Người dùng hệ thống (vừa là khách hàng vừa là tài khoản đăng nhập).
 * {@code userRole} quyết định quyền: ADMIN (toàn quyền) hoặc CUSTOMER (chỉ mua và xem hoá đơn của mình).
 * Mật khẩu lưu dưới dạng băm BCrypt.
 */
@Entity
@Table(name = "customers")
public class CustomerEntity {

    @Id
    @Column(name = "customer_id", length = 100, nullable = false)
    private String customerId;

    @Column(name = "customer_name", length = 100, nullable = false)
    private String customerName;

    @Column(name = "username", length = 100)
    private String username;

    @Column(name = "password", length = 100)
    private String password;

    @Column(name = "user_role", length = 100)
    private String userRole;

    public CustomerEntity() {
    }

    public CustomerEntity(String customerId, String customerName, String username, String password, String userRole) {
        this.customerId = customerId;
        this.customerName = customerName;
        this.username = username;
        this.password = password;
        this.userRole = userRole;
    }

    public String getCustomerId() {
        return customerId;
    }

    public void setCustomerId(String customerId) {
        this.customerId = customerId;
    }

    public String getCustomerName() {
        return customerName;
    }

    public void setCustomerName(String customerName) {
        this.customerName = customerName;
    }

    public String getUsername() {
        return username;
    }

    public void setUsername(String username) {
        this.username = username;
    }

    public String getPassword() {
        return password;
    }

    public void setPassword(String password) {
        this.password = password;
    }

    public String getUserRole() {
        return userRole;
    }

    public void setUserRole(String userRole) {
        this.userRole = userRole;
    }
}
