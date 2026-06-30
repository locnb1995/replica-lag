package com.locnb2.replica_lag.infras.config;

/**
 * ThreadLocal mang cờ "buộc đọc từ PRIMARY" cho request hiện tại.
 *
 * Cờ này được set bởi {@link StickyPrimaryFilter} khi phát hiện client
 * đang trong sticky window (header X-Read-Primary còn hạn).
 * {@link RoutingDataSource} đọc cờ này để override routing thông thường.
 *
 * Phải gọi {@link #clear()} ở cuối mỗi request (trong finally của filter)
 * để tránh leak sang request khác trong cùng thread pool.
 */
public final class ReadSourceContext {

    private ReadSourceContext() {}

    private static final ThreadLocal<Boolean> FORCE_PRIMARY = ThreadLocal.withInitial(() -> false);

    public static void forcePrimary() {
        FORCE_PRIMARY.set(true);
    }

    public static boolean isForcePrimary() {
        return Boolean.TRUE.equals(FORCE_PRIMARY.get());
    }

    public static void clear() {
        FORCE_PRIMARY.remove();
    }
}
