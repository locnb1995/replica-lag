package com.locnb2.replica_lag.infras.security;

import com.locnb2.replica_lag.infras.config.StickyPrimaryFilter;
import com.locnb2.replica_lag.infras.constant.UserRole;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpMethod;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.authentication.UsernamePasswordAuthenticationFilter;

@Configuration
public class SecurityConfig {

    private final JwtUtil jwtUtil;
    private final RestAuthenticationEntryPoint authenticationEntryPoint;
    private final RestAccessDeniedHandler accessDeniedHandler;

    /**
     * Cửa sổ sticky primary (ms). Bind từ app.sticky-primary.window-ms trong application.yaml.
     * Default 500ms — đủ để cover replica lag trên hầu hết môi trường production.
     */
    @Value("${app.sticky-primary.window-ms:500}")
    private long stickyWindowMs;

    /** Dùng chung secret với JWT để ký token sticky — không cần thêm config. */
    @Value("${app.jwt.secret}")
    private String jwtSecret;

    public SecurityConfig(JwtUtil jwtUtil,
                          RestAuthenticationEntryPoint authenticationEntryPoint,
                          RestAccessDeniedHandler accessDeniedHandler) {
        this.jwtUtil = jwtUtil;
        this.authenticationEntryPoint = authenticationEntryPoint;
        this.accessDeniedHandler = accessDeniedHandler;
    }

    @Bean
    public PasswordEncoder passwordEncoder() {
        return new BCryptPasswordEncoder();
    }

    @Bean
    public SecurityFilterChain securityFilterChain(HttpSecurity http) throws Exception {
        http
                .csrf(csrf -> csrf.disable())
                .httpBasic(basic -> basic.disable())
                .formLogin(form -> form.disable())
                .sessionManagement(sm -> sm.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
                .authorizeHttpRequests(auth -> auth
                        // Đăng nhập: công khai.
                        .requestMatchers("/api/auth/**").permitAll()
                        // Mọi thao tác quản trị chỉ dành cho ADMIN.
                        .requestMatchers("/api/admin/**").hasRole(UserRole.ADMIN)
                        // Xem danh mục sản phẩm: cần đăng nhập.
                        .requestMatchers(HttpMethod.GET, "/api/products/**").authenticated()
                        .anyRequest().authenticated())
                .exceptionHandling(ex -> ex
                        .authenticationEntryPoint(authenticationEntryPoint)
                        .accessDeniedHandler(accessDeniedHandler))
                // StickyPrimaryFilter phải chạy TRƯỚC JwtAuthenticationFilter:
                // filter này chỉ đọc/ghi header và set ThreadLocal, không cần auth.
                .addFilterBefore(new StickyPrimaryFilter(stickyWindowMs, jwtSecret),
                        UsernamePasswordAuthenticationFilter.class)
                .addFilterBefore(new JwtAuthenticationFilter(jwtUtil),
                        UsernamePasswordAuthenticationFilter.class);
        return http.build();
    }
}
