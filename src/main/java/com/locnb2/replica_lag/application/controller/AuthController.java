package com.locnb2.replica_lag.application.controller;

import com.locnb2.replica_lag.application.dto.ApiResponse;
import com.locnb2.replica_lag.application.dto.LoginRequest;
import com.locnb2.replica_lag.application.dto.LoginResponse;
import com.locnb2.replica_lag.domain.service.AuthService;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/auth")
public class AuthController {

    private final AuthService authService;

    public AuthController(AuthService authService) {
        this.authService = authService;
    }

    /** Đăng nhập, trả JWT khi thành công. */
    @PostMapping("/login")
    public ApiResponse<LoginResponse> login(@RequestBody LoginRequest request) {
        AuthService.LoginResult result = authService.login(request.username(), request.password());
        return ApiResponse.success(new LoginResponse(result.token(), result.customerId(), result.role()));
    }
}
