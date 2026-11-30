package cn.sihaoran.ai.controller;

import cn.sihaoran.ai.common.ApiResponse;
import cn.sihaoran.ai.dto.auth.AuthResponse;
import cn.sihaoran.ai.dto.auth.LoginRequest;
import cn.sihaoran.ai.dto.auth.RefreshRequest;
import cn.sihaoran.ai.dto.auth.RegisterRequest;
import cn.sihaoran.ai.security.SecurityUtils;
import cn.sihaoran.ai.service.AuthService;
import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/auth")
public class AuthController {

    private final AuthService authService;

    public AuthController(AuthService authService) {
        this.authService = authService;
    }

    @PostMapping("/register")
    public ApiResponse<AuthResponse> register(@Valid @RequestBody RegisterRequest request) {
        return ApiResponse.ok(authService.register(request));
    }

    @PostMapping("/login")
    public ApiResponse<AuthResponse> login(@Valid @RequestBody LoginRequest request) {
        return ApiResponse.ok(authService.login(request));
    }

    @PostMapping("/refresh")
    public ApiResponse<AuthResponse> refresh(@Valid @RequestBody RefreshRequest request) {
        return ApiResponse.ok(authService.refresh(request));
    }

    @GetMapping("/me")
    public ApiResponse<AuthResponse.UserProfile> me() {
        return ApiResponse.ok(authService.me(SecurityUtils.currentUser()));
    }
}
