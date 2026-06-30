package com.locnb2.replica_lag.application.dto;

import com.locnb2.replica_lag.infras.entity.CustomerEntity;

public record CustomerResponse(String customerId, String customerName, String username, String role) {

    public static CustomerResponse from(CustomerEntity entity) {
        return new CustomerResponse(entity.getCustomerId(), entity.getCustomerName(),
                entity.getUsername(), entity.getUserRole());
    }
}
