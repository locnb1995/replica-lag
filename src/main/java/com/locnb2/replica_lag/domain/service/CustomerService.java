package com.locnb2.replica_lag.domain.service;

import com.locnb2.replica_lag.domain.exception.BusinessException;
import com.locnb2.replica_lag.infras.constant.ErrorCode;
import com.locnb2.replica_lag.infras.constant.UserRole;
import com.locnb2.replica_lag.infras.constant.ValidationPattern;
import com.locnb2.replica_lag.infras.entity.CustomerEntity;
import com.locnb2.replica_lag.infras.repository.CustomerRepository;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Nghiệp vụ quản lý customer (chỉ admin gọi): tạo customer mới (role CUSTOMER).
 */
@Service
public class CustomerService {

    private final CustomerRepository customerRepository;
    private final PasswordEncoder passwordEncoder;

    public CustomerService(CustomerRepository customerRepository,
                           PasswordEncoder passwordEncoder) {
        this.customerRepository = customerRepository;
        this.passwordEncoder = passwordEncoder;
    }

    /**
     * Tạo customer mới (role CUSTOMER). Ghi vào primary.
     */
    @Transactional
    public CustomerEntity createCustomer(String customerId, String customerName, String username, String rawPassword) {
        if (isBlank(customerId) || isBlank(customerName) || isBlank(username) || isBlank(rawPassword)) {
            throw new BusinessException(ErrorCode.MISSING_REQUIRED_FIELD);
        }
        if (!customerId.matches(ValidationPattern.ID)) {
            throw new BusinessException(ErrorCode.INVALID_CUSTOMER_ID);
        }
        if (!customerName.matches(ValidationPattern.NAME)) {
            throw new BusinessException(ErrorCode.INVALID_CUSTOMER_NAME);
        }
        if (customerRepository.existsById(customerId)) {
            throw new BusinessException(ErrorCode.CUSTOMER_ALREADY_EXISTS);
        }
        if (customerRepository.existsByUsername(username)) {
            throw new BusinessException(ErrorCode.USERNAME_ALREADY_EXISTS);
        }

        CustomerEntity customer = new CustomerEntity(customerId, customerName, username,
                passwordEncoder.encode(rawPassword), UserRole.CUSTOMER);
        return customerRepository.save(customer);
    }

    private boolean isBlank(String s) {
        return s == null || s.isBlank();
    }
}
