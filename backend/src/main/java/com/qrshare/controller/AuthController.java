package com.qrshare.controller;
import com.qrshare.dto.AuthDtos;
import com.qrshare.security.TokenService;
import com.qrshare.security.UserPrincipal;
import com.qrshare.service.AuthService;
import jakarta.validation.Valid;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;
import java.util.Map;
@RestController @RequestMapping("/api/auth")
public class AuthController {
    private final AuthService authService;
    private final TokenService tokenService;
    public AuthController(AuthService authService, TokenService tokenService) { this.authService = authService; this.tokenService = tokenService; }
    @PostMapping("/register") public AuthDtos.AuthResponse register(@Valid @RequestBody AuthDtos.RegisterRequest req) { return authService.register(req); }
    @PostMapping("/login") public AuthDtos.AuthResponse login(@Valid @RequestBody AuthDtos.LoginRequest req) { return authService.login(req); }
    @PostMapping("/logout") public Map<String, String> logout(@RequestHeader(value = "Authorization", required = false) String header) {
        if (header != null && header.startsWith("Bearer ")) tokenService.revoke(header.substring(7).trim());
        return Map.of("message", "已退出登录");
    }
    @GetMapping("/me") public AuthDtos.UserResponse me(@AuthenticationPrincipal UserPrincipal me) { return authService.me(me); }
    @PutMapping("/me") public AuthDtos.UserResponse updateMe(@AuthenticationPrincipal UserPrincipal me, @Valid @RequestBody AuthDtos.ProfileUpdateRequest req) { return authService.updateProfile(me, req); }
}
