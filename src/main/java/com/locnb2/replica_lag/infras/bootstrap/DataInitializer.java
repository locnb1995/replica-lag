package com.locnb2.replica_lag.infras.bootstrap;

import com.locnb2.replica_lag.infras.constant.UserRole;
import com.locnb2.replica_lag.infras.entity.CustomerEntity;
import com.locnb2.replica_lag.infras.repository.CustomerRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.CommandLineRunner;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;

/**
 * Seed một tài khoản ADMIN lúc khởi động nếu chưa có (vì tạo customer cần quyền admin -> phải có admin đầu tiên).
 * Ghi thẳng vào primary. Bật/tắt qua app.bootstrap.admin.enabled.
 */
@Component
public class DataInitializer implements CommandLineRunner {

    private static final Logger log = LoggerFactory.getLogger(DataInitializer.class);

    private final CustomerRepository customerRepository;
    private final PasswordEncoder passwordEncoder;

    @Value("${app.bootstrap.admin.enabled:true}")
    private boolean enabled;
    @Value("${app.bootstrap.admin.customer-id:ADMIN}")
    private String adminCustomerId;
    @Value("${app.bootstrap.admin.customer-name:SYSTEM ADMIN}")
    private String adminCustomerName;
    @Value("${app.bootstrap.admin.username:admin}")
    private String adminUsername;
    @Value("${app.bootstrap.admin.password:admin123}")
    private String adminPassword;

    public DataInitializer(CustomerRepository customerRepository, PasswordEncoder passwordEncoder) {
        this.customerRepository = customerRepository;
        this.passwordEncoder = passwordEncoder;
    }

    @Override
    public void run(String... args) {
        if (!enabled) {
            return;
        }
        if (customerRepository.existsByUsername(adminUsername)) {
            log.info("Bootstrap admin '{}' đã tồn tại, bỏ qua seed.", adminUsername);
            return;
        }
        CustomerEntity admin = new CustomerEntity(
                adminCustomerId, adminCustomerName, adminUsername,
                passwordEncoder.encode(adminPassword), UserRole.ADMIN);
        customerRepository.save(admin);
        log.info("Đã seed tài khoản admin: username='{}' (đổi mật khẩu mặc định trong production!).", adminUsername);
    }
}
