package com.locnb2.replica_lag.application.dto;

public record CreateCustomerRequest(String customerId, String customerName, String username, String password) {
}
