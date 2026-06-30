package com.locnb2.replica_lag.infras.config;

import org.springframework.jdbc.datasource.lookup.AbstractRoutingDataSource;
import org.springframework.transaction.support.TransactionSynchronizationManager;

/**
 * Chọn datasource theo thứ tự ưu tiên:
 *
 * <ol>
 *   <li><b>Sticky primary</b> — {@link ReadSourceContext#isForcePrimary()} = true:
 *       client vừa thực hiện ghi và đang trong sticky window →
 *       đọc từ PRIMARY để tránh "read-your-writes" violation do replica lag.</li>
 *   <li><b>Transaction readOnly</b> — không có sticky, transaction đánh dấu readOnly →
 *       REPLICA (trường hợp thông thường, tận dụng bản sao để giảm tải primary).</li>
 *   <li><b>Default</b> — ghi hoặc không có transaction → PRIMARY.</li>
 * </ol>
 *
 * Cần đi cùng {@link org.springframework.jdbc.datasource.LazyConnectionDataSourceProxy}
 * để quyết định routing chỉ xảy ra SAU khi transaction đã set cờ readOnly.
 */
public class RoutingDataSource extends AbstractRoutingDataSource {

    public static final String PRIMARY = "PRIMARY";
    public static final String REPLICA = "REPLICA";

    @Override
    protected Object determineCurrentLookupKey() {
        // Ưu tiên 1: sticky primary (client vừa ghi, cần đảm bảo read-your-writes)
        if (ReadSourceContext.isForcePrimary()) {
            return PRIMARY;
        }
        // Ưu tiên 2: routing theo transaction readOnly như bình thường
        return TransactionSynchronizationManager.isCurrentTransactionReadOnly() ? REPLICA : PRIMARY;
    }
}
