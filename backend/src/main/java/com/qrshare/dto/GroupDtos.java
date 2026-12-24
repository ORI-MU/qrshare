package com.qrshare.dto;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import java.time.Instant;
import java.util.List;
public final class GroupDtos {
    private GroupDtos() {}
    public record CreateGroupRequest(
            @NotBlank(message = "群组名称不能为空") @Size(min = 2, max = 40, message = "群组名称为 2-40 个字符") String name,
            @Size(max = 200, message = "群组简介最多 200 个字符") String description) {}
    public record UpdateGroupRequest(
            @NotBlank(message = "群组名称不能为空") @Size(min = 2, max = 40, message = "群组名称为 2-40 个字符") String name,
            @Size(max = 200, message = "群组简介最多 200 个字符") String description) {}
    public record JoinGroupRequest(@NotBlank(message = "请填写邀请码或邀请链接") String code) {}
    public record MemberResponse(Long userId, String username, String displayName, String role, Instant joinedAt) {}
    public record GroupSummary(Long id, String name, String description, String inviteCode, String role, long memberCount, long qrCount, String ownerName, Instant createdAt) {}
    public record GroupDetail(Long id, String name, String description, String inviteCode, String role, long memberCount, long qrCount, String ownerName, Instant createdAt, List<MemberResponse> members) {}
}
