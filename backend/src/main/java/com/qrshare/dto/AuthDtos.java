package com.qrshare.dto;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
public final class AuthDtos {
    private AuthDtos() {}
    public record RegisterRequest(
            @NotBlank(message = "用户名不能为空") @Pattern(regexp = "^[a-zA-Z0-9_]{3,20}$", message = "用户名为 3-20 位字母、数字或下划线") String username,
            @NotBlank(message = "密码不能为空") @Size(min = 6, max = 64, message = "密码长度需为 6-64 位") String password,
            @NotBlank(message = "昵称不能为空") @Size(max = 30, message = "昵称最多 30 个字符") String displayName,
            @Email(message = "邮箱格式不正确") @Size(max = 100) String email) {}
    public record LoginRequest(@NotBlank(message = "用户名不能为空") String username, @NotBlank(message = "密码不能为空") String password) {}
    public record ProfileUpdateRequest(
            @NotBlank(message = "昵称不能为空") @Size(max = 30, message = "昵称最多 30 个字符") String displayName,
            @Email(message = "邮箱格式不正确") @Size(max = 100) String email) {}
    public record UserResponse(Long id, String username, String displayName, String email, String role) {}
    public record AuthResponse(String token, UserResponse user) {}
}
