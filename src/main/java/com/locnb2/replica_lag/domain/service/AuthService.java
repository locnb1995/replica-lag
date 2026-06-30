package com.locnb2.replica_lag.domain.service;

import com.locnb2.replica_lag.domain.exception.BusinessException;
import com.locnb2.replica_lag.infras.constant.ErrorCode;
import com.locnb2.replica_lag.infras.entity.CustomerEntity;
import com.locnb2.replica_lag.infras.repository.CustomerRepository;
import com.locnb2.replica_lag.infras.security.JwtUtil;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Xử lý đăng nhập: xác thực username/password và sinh JWT.
 */
@Service
public class AuthService {

    private final CustomerRepository customerRepository;
    private final PasswordEncoder passwordEncoder;
    private final JwtUtil jwtUtil;

    public AuthService(CustomerRepository customerRepository,
                       PasswordEncoder passwordEncoder,
                       JwtUtil jwtUtil) {
        this.customerRepository = customerRepository;
        this.passwordEncoder = passwordEncoder;
        this.jwtUtil = jwtUtil;
    }

    /**
     * Đăng nhập. Trả về JWT nếu username/password hợp lệ.
     * Đọc thông tin đăng nhập từ replica (readOnly) — phù hợp với mục tiêu tách read/write.
     */
    @Transactional(readOnly = true)
    public LoginResult login(String username, String rawPassword) {
        if (username == null || username.isBlank() || rawPassword == null || rawPassword.isBlank()) {
            throw new BusinessException(ErrorCode.MISSING_REQUIRED_FIELD);
        }

        CustomerEntity customer = customerRepository.findByUsername(username)
                .orElseThrow(() -> new BusinessException(ErrorCode.INVALID_CREDENTIALS));

        if (customer.getPassword() == null
                || !passwordEncoder.matches(rawPassword, customer.getPassword())) {
            throw new BusinessException(ErrorCode.INVALID_CREDENTIALS);
        }

        String token = jwtUtil.generateToken(customer.getUsername(), customer.getCustomerId(), customer.getUserRole());
        return new LoginResult(token, customer.getCustomerId(), customer.getUserRole());
    }

    /**
     * Kết quả đăng nhập gửi cho tầng application.
     */
    public record LoginResult(String token, String customerId, String role) {
    }
}
