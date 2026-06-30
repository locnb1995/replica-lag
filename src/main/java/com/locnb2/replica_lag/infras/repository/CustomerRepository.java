package com.locnb2.replica_lag.infras.repository;

import com.locnb2.replica_lag.infras.entity.CustomerEntity;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.Optional;

/** Truy vấn khách hàng theo id và theo username (dùng cho đăng nhập / kiểm tra trùng). */
@Repository
public interface CustomerRepository extends JpaRepository<CustomerEntity, String> {

    /** Tìm theo username để xác thực đăng nhập. */
    Optional<CustomerEntity> findByUsername(String username);

    /** Kiểm tra username đã tồn tại chưa (chặn tạo trùng). */
    boolean existsByUsername(String username);
}
