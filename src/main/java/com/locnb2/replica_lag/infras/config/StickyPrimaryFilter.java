package com.locnb2.replica_lag.infras.config;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.web.filter.OncePerRequestFilter;

import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.security.InvalidKeyException;
import java.security.NoSuchAlgorithmException;
import java.time.Instant;
import java.util.HexFormat;

/**
 * Servlet filter thực hiện "sticky primary" sau khi ghi, với header được ký HMAC-SHA256
 * để client không thể tự tạo hoặc giả mạo token.
 *
 * <h3>Format header</h3>
 * <pre>
 *   X-Read-Primary: &lt;expiresAt&gt;.&lt;hmac&gt;
 *   Ví dụ:           1782706900574.a3f9c2d1e8b4...
 * </pre>
 * {@code expiresAt} là epoch-ms hết hạn. {@code hmac} là HMAC-SHA256 của chuỗi
 * {@code "<expiresAt>"} dùng {@code signingSecret}. Nếu client sửa {@code expiresAt}
 * thì HMAC sẽ không khớp → server reject, không force primary.
 *
 * <h3>Khi nhận request ĐỌC (GET)</h3>
 * <ol>
 *   <li>Parse và verify HMAC của header {@code X-Read-Primary}.</li>
 *   <li>Nếu hợp lệ và chưa hết hạn → {@link ReadSourceContext#forcePrimary()}.</li>
 *   <li>Nếu sai chữ ký, hết hạn, hoặc không có header → routing thông thường (REPLICA).</li>
 * </ol>
 *
 * <h3>Khi nhận request GHI thành công (2xx)</h3>
 * <ol>
 *   <li>Tính {@code expiresAt = now + windowMs}.</li>
 *   <li>Ký HMAC, trả về header {@code X-Read-Primary: expiresAt.hmac}.</li>
 * </ol>
 */
public class StickyPrimaryFilter extends OncePerRequestFilter {

    private static final Logger log = LoggerFactory.getLogger(StickyPrimaryFilter.class);

    public static final String HEADER_NAME = "X-Read-Primary";
    private static final String HMAC_ALGORITHM = "HmacSHA256";
    private static final String SEPARATOR = ".";

    private final long stickyWindowMs;
    private final byte[] signingSecret;

    public StickyPrimaryFilter(long stickyWindowMs, String signingSecret) {
        this.stickyWindowMs = stickyWindowMs;
        // Dùng cùng secret với JWT để không cần thêm config.
        this.signingSecret = signingSecret.getBytes(StandardCharsets.UTF_8);
    }

    @Override
    protected void doFilterInternal(HttpServletRequest request,
                                    HttpServletResponse response,
                                    FilterChain chain) throws ServletException, IOException {
        try {
            String method = request.getMethod();

            if (!isWriteMethod(method)) {
                // ── ĐỌC: verify header trước khi tin ──
                String headerValue = request.getHeader(HEADER_NAME);
                if (headerValue != null) {
                    VerifyResult result = verifyToken(headerValue);
                    switch (result) {
                        case VALID -> {
                            ReadSourceContext.forcePrimary();
                            log.debug("[StickyPrimary] {} {} → PRIMARY (sticky valid)",
                                    method, request.getRequestURI());
                        }
                        case EXPIRED ->
                            log.debug("[StickyPrimary] {} {} → REPLICA (sticky expired)",
                                    method, request.getRequestURI());
                        case INVALID ->
                            // Chữ ký sai: client tự tạo hoặc bị tamper → log warn, bỏ qua
                            log.warn("[StickyPrimary] {} {} → REPLICA (invalid signature, possible tampering)",
                                    method, request.getRequestURI());
                    }
                } else {
                    log.debug("[StickyPrimary] {} {} → REPLICA (no header)",
                            method, request.getRequestURI());
                }
            }

            chain.doFilter(request, response);

            if (isWriteMethod(method) && isSuccessfulWrite(response.getStatus())) {
                // ── GHI THÀNH CÔNG: cấp token có chữ ký ──
                String token = issueToken();
                response.setHeader(HEADER_NAME, token);
                log.debug("[StickyPrimary] {} {} → issued signed token (window={}ms)",
                        method, request.getRequestURI(), stickyWindowMs);
            }

        } finally {
            ReadSourceContext.clear();
        }
    }

    // ── Token helpers ────────────────────────────────────────────────────────

    /**
     * Tạo token mới: {@code "<expiresAt>.<hmac>"}.
     */
    private String issueToken() {
        long expiresAt = Instant.now().toEpochMilli() + stickyWindowMs;
        String payload = String.valueOf(expiresAt);
        String hmac = computeHmac(payload);
        return payload + SEPARATOR + hmac;
    }

    /**
     * Verify token từ client.
     * Format kỳ vọng: {@code "<expiresAt>.<hmac>"}
     */
    private VerifyResult verifyToken(String token) {
        int dot = token.indexOf(SEPARATOR);
        if (dot < 0) return VerifyResult.INVALID;

        String payload = token.substring(0, dot);
        String receivedHmac = token.substring(dot + 1);

        // 1. Verify chữ ký trước (constant-time để tránh timing attack)
        String expectedHmac = computeHmac(payload);
        if (!constantTimeEquals(expectedHmac, receivedHmac)) {
            return VerifyResult.INVALID;
        }

        // 2. Chữ ký hợp lệ, kiểm tra TTL
        try {
            long expiresAt = Long.parseLong(payload);
            return Instant.now().toEpochMilli() < expiresAt
                    ? VerifyResult.VALID
                    : VerifyResult.EXPIRED;
        } catch (NumberFormatException e) {
            return VerifyResult.INVALID;
        }
    }

    private String computeHmac(String data) {
        try {
            Mac mac = Mac.getInstance(HMAC_ALGORITHM);
            mac.init(new SecretKeySpec(signingSecret, HMAC_ALGORITHM));
            byte[] raw = mac.doFinal(data.getBytes(StandardCharsets.UTF_8));
            return HexFormat.of().formatHex(raw);
        } catch (NoSuchAlgorithmException | InvalidKeyException e) {
            throw new IllegalStateException("HMAC-SHA256 không khả dụng", e);
        }
    }

    /**
     * So sánh hai string theo constant time để tránh timing attack:
     * kẻ tấn công không thể đoán được chữ ký từ thời gian phản hồi.
     */
    private static boolean constantTimeEquals(String a, String b) {
        if (a.length() != b.length()) return false;
        int diff = 0;
        for (int i = 0; i < a.length(); i++) {
            diff |= a.charAt(i) ^ b.charAt(i);
        }
        return diff == 0;
    }

    // ── Utils ────────────────────────────────────────────────────────────────

    private enum VerifyResult { VALID, EXPIRED, INVALID }

    private static boolean isWriteMethod(String method) {
        return "POST".equalsIgnoreCase(method)
                || "PUT".equalsIgnoreCase(method)
                || "DELETE".equalsIgnoreCase(method)
                || "PATCH".equalsIgnoreCase(method);
    }

    private static boolean isSuccessfulWrite(int status) {
        return status >= 200 && status < 300;
    }
}
