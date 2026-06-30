package com.locnb2.replica_lag;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;

/**
 * Điểm khởi động ứng dụng.
 *
 * Dịch vụ quản lý khách hàng / sản phẩm / hoá đơn, kết nối tới HAI Postgres theo cơ chế
 * primary–replica (streaming replication). Read/write được định tuyến tự động:
 * ghi -> primary, đọc (transaction readOnly) -> replica. Xem {@code infras.config} để biết
 * cơ chế định tuyến và "sticky primary" chống đọc dữ liệu cũ (read-your-writes) do replica lag.
 */
@SpringBootApplication
public class ReplicaLagApplication {

	public static void main(String[] args) {
		SpringApplication.run(ReplicaLagApplication.class, args);
	}

}
