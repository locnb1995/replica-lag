package com.locnb2.replica_lag.infras.config;

import com.zaxxer.hikari.HikariDataSource;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.jdbc.DataSourceBuilder;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Primary;
import org.springframework.jdbc.datasource.LazyConnectionDataSourceProxy;

import javax.sql.DataSource;
import java.util.HashMap;
import java.util.Map;

/**
 * Cấu hình hai datasource (primary + replica) và một RoutingDataSource định tuyến read/write.
 *
 * JPA/Hibernate sẽ dùng bean @Primary {@link #dataSource} — là một LazyConnectionDataSourceProxy
 * bọc RoutingDataSource. Nhờ "lazy", connection chỉ được lấy khi câu lệnh đầu tiên chạy, tức là
 * sau khi transaction đã set cờ readOnly -> định tuyến mới chính xác.
 */
@Configuration
public class DataSourceConfig {

    /** DataSource tới Postgres primary (đọc-ghi). Bind từ spring.datasource.primary. */
    @Bean
    @ConfigurationProperties("spring.datasource.primary")
    public DataSource primaryDataSource() {
        return DataSourceBuilder.create().type(HikariDataSource.class).build();
    }

    /** DataSource tới Postgres replica (chỉ đọc). Bind từ spring.datasource.replica. */
    @Bean
    @ConfigurationProperties("spring.datasource.replica")
    public DataSource replicaDataSource() {
        return DataSourceBuilder.create().type(HikariDataSource.class).build();
    }

    /**
     * DataSource chính mà toàn ứng dụng dùng: RoutingDataSource (primary/replica) được bọc lazy.
     * Default target = primary để các thao tác ngoài transaction (vd Hibernate sinh schema) đi vào primary.
     */
    @Bean
    @Primary
    public DataSource dataSource(@Qualifier("primaryDataSource") DataSource primary,
                                 @Qualifier("replicaDataSource") DataSource replica) {
        RoutingDataSource routing = new RoutingDataSource();
        Map<Object, Object> targets = new HashMap<>();
        targets.put(RoutingDataSource.PRIMARY, primary);
        targets.put(RoutingDataSource.REPLICA, replica);
        routing.setTargetDataSources(targets);
        routing.setDefaultTargetDataSource(primary);
        routing.afterPropertiesSet();
        return new LazyConnectionDataSourceProxy(routing);
    }
}
