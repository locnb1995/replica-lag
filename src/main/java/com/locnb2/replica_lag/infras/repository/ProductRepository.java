package com.locnb2.replica_lag.infras.repository;

import com.locnb2.replica_lag.infras.entity.ProductEntity;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.stereotype.Repository;

@Repository
public interface ProductRepository extends JpaRepository<ProductEntity, String> {

    /**
     * Trừ tồn kho nguyên tử kèm điều kiện đủ hàng: vừa kiểm tra vừa trừ trong 1 câu lệnh có khóa dòng.
     * Trả về số dòng bị tác động (0 = không tồn tại HOẶC không đủ tồn kho) -> chống bán quá khi mua song song.
     */
    @Modifying
    @Query("update ProductEntity p set p.stock = p.stock - :qty "
            + "where p.productId = :productId and p.stock >= :qty")
    int decreaseStock(String productId, int qty);

    /** Cộng trả lại tồn kho (dùng khi huỷ hoá đơn). */
    @Modifying
    @Query("update ProductEntity p set p.stock = p.stock + :qty where p.productId = :productId")
    int increaseStock(String productId, int qty);
}
