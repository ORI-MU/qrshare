package com.qrshare.dto;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import java.time.Instant;
import java.util.List;
import java.util.Map;

/** 管理员后台接口使用的 DTO。管理员可以跨群组查看和维护所有业务数据。 */
public final class AdminDtos {
    private AdminDtos() {}

    public record Overview(
            long users, long admins, long groups, long qrCodes, long scans,
            long sessions, long activeSessions,
            long storageUsedBytes, long storageQuotaBytes,
            String storageProvider, String baseUrl,
            Map<String, Long> typeCounts, Map<String, Long> statusCounts) {}

    public record UserView(
            Long id, String username, String displayName, String email, String role, Instant createdAt,
            long ownedGroups, long groupCount, long createdQrCodes, long sessionCount) {}

    public record UserCreateRequest(
            @NotBlank(message = "用户名不能为空") @Pattern(regexp = "^[a-zA-Z0-9_]{3,20}$", message = "用户名为 3-20 位字母、数字或下划线") String username,
            @NotBlank(message = "密码不能为空") @Size(min = 6, max = 64, message = "密码长度需为 6-64 位") String password,
            @NotBlank(message = "昵称不能为空") @Size(max = 30, message = "昵称最多 30 个字符") String displayName,
            @Email(message = "邮箱格式不正确") @Size(max = 100) String email,
            @Pattern(regexp = "USER|ADMIN", message = "角色只能是 USER 或 ADMIN") String role) {}

    public record UserUpdateRequest(
            @Size(min = 1, max = 30, message = "昵称需为 1-30 个字符") String displayName,
            @Email(message = "邮箱格式不正确") @Size(max = 100) String email,
            @Pattern(regexp = "USER|ADMIN", message = "角色只能是 USER 或 ADMIN") String role,
            @Size(min = 6, max = 64, message = "密码长度需为 6-64 位") String password) {}

    public record GroupView(
            Long id, String name, String description, String inviteCode,
            Long ownerId, String ownerUsername, String ownerName,
            long memberCount, long qrCount, long scanTotal, Instant createdAt) {}

    public record MemberView(Long userId, String username, String displayName, String role, Instant joinedAt) {}

    public record GroupDetail(
            Long id, String name, String description, String inviteCode,
            Long ownerId, String ownerUsername, String ownerName,
            long memberCount, long qrCount, long scanTotal, Instant createdAt,
            List<MemberView> members) {}

    public record GroupCreateRequest(
            @NotBlank(message = "群组名称不能为空") @Size(min = 2, max = 40, message = "群组名称为 2-40 个字符") String name,
            @Size(max = 200, message = "群组简介最多 200 个字符") String description,
            @NotNull(message = "请选择群主") Long ownerId) {}

    public record GroupUpdateRequest(
            @NotBlank(message = "群组名称不能为空") @Size(min = 2, max = 40, message = "群组名称为 2-40 个字符") String name,
            @Size(max = 200, message = "群组简介最多 200 个字符") String description,
            Long ownerId) {}

    public record ScanView(
            Long id, Long qrCodeId, String qrTitle, String qrType,
            Long groupId, String groupName, Instant scannedAt, String ipAddress, String userAgent) {}

    public record SessionView(
            Long id, Long userId, String username, String displayName,
            Instant createdAt, Instant expiresAt, boolean active) {}
}