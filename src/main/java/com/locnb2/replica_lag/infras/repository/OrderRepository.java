package com.locnb2.replica_lag.infras.repository;

import com.locnb2.replica_lag.infras.entity.OrderEntity;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface OrderRepository extends JpaRepository<OrderEntity, Long> {

    /** Các order của một khách hàng (mới nhất trước). */
    @EntityGraph(attributePaths = "items")
    List<OrderEntity> findByCustomerIdOrderByIdDesc(String customerId);

    /** Tất cả order (admin xem toàn bộ, mới nhất trước). */
    @EntityGraph(attributePaths = "items")
    List<OrderEntity> findAllByOrderByIdDesc();

    /** Một order kèm danh sách item (tránh N+1 khi map response). */
    @EntityGraph(attributePaths = "items")
    Optional<OrderEntity> findWithItemsById(Long id);
}
