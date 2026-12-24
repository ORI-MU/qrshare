package com.qrshare.service;
import com.qrshare.dto.AuthDtos;
import com.qrshare.entity.User;
import com.qrshare.exception.ApiException;
import com.qrshare.repository.UserRepository;
import com.qrshare.security.TokenService;
import com.qrshare.security.UserPrincipal;
import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import java.time.Instant;
@Service
public class AuthService {
    private final UserRepository users;
    private final PasswordEncoder encoder;
    private final TokenService tokens;
    public AuthService(UserRepository users, PasswordEncoder encoder, TokenService tokens) { this.users = users; this.encoder = encoder; this.tokens = tokens; }
    public static AuthDtos.UserResponse toUserResponse(User u) { return new AuthDtos.UserResponse(u.getId(), u.getUsername(), u.getDisplayName(), u.getEmail(), u.getRole()); }
    @Transactional
    public AuthDtos.AuthResponse register(AuthDtos.RegisterRequest req) {
        String username = req.username().trim().toLowerCase();
        if (users.existsByUsername(username)) throw new ApiException(HttpStatus.CONFLICT, "这个用户名已被使用，换一个试试");
        User u = new User();
        u.setUsername(username);
        u.setPasswordHash(encoder.encode(req.password()));
        u.setDisplayName(req.displayName().trim());
        u.setEmail(trimToNull(req.email()));
        u.setRole("USER");
        u.setCreatedAt(Instant.now());
        users.save(u);
        String token = tokens.create(u);
        return new AuthDtos.AuthResponse(token, toUserResponse(u));
    }
    @Transactional
    public AuthDtos.AuthResponse login(AuthDtos.LoginRequest req) {
        String username = req.username().trim().toLowerCase();
        User u = users.findByUsername(username).orElseThrow(() -> new ApiException(HttpStatus.UNAUTHORIZED, "用户名或密码不正确"));
        if (!encoder.matches(req.password(), u.getPasswordHash())) throw new ApiException(HttpStatus.UNAUTHORIZED, "用户名或密码不正确");
        String token = tokens.create(u);
        return new AuthDtos.AuthResponse(token, toUserResponse(u));
    }
    @Transactional(readOnly = true)
    public AuthDtos.UserResponse me(UserPrincipal me) {
        User u = users.findById(me.id()).orElseThrow(() -> new ApiException(HttpStatus.UNAUTHORIZED, "账号不存在或登录状态已失效"));
        return toUserResponse(u);
    }
    @Transactional
    public AuthDtos.UserResponse updateProfile(UserPrincipal me, AuthDtos.ProfileUpdateRequest req) {
        User u = users.findById(me.id()).orElseThrow(() -> new ApiException(HttpStatus.UNAUTHORIZED, "账号不存在或登录状态已失效"));
        u.setDisplayName(req.displayName().trim());
        u.setEmail(trimToNull(req.email()));
        users.save(u);
        return toUserResponse(u);
    }
    private static String trimToNull(String s) { if (s == null) return null; String t = s.trim(); return t.isEmpty() ? null : t; }
}
