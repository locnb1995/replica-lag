package com.locnb2.replica_lag.application.controller;

import com.locnb2.replica_lag.application.dto.ApiResponse;
import com.locnb2.replica_lag.application.dto.CreateCustomerRequest;
import com.locnb2.replica_lag.application.dto.CustomerResponse;
import com.locnb2.replica_lag.domain.service.CustomerService;
import com.locnb2.replica_lag.infras.entity.CustomerEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * API dành riêng cho ADMIN (đường dẫn /api/admin/** được bảo vệ ở SecurityConfig).
 */
@RestController
@RequestMapping("/api/admin/customers")
public class AdminCustomerController {

    private final CustomerService customerService;

    public AdminCustomerController(CustomerService customerService) {
        this.customerService = customerService;
    }

    /** Tạo customer mới (role CUSTOMER). */
    @PostMapping
    public ApiResponse<CustomerResponse> createCustomer(@RequestBody CreateCustomerRequest request) {
        CustomerEntity created = customerService.createCustomer(
                request.customerId(),
                request.customerName(),
                request.username(),
                request.password());
        return ApiResponse.success(CustomerResponse.from(created));
    }
}
