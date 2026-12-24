package com.qrshare.dto;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.time.Instant;
import java.util.List;
public final class QrDtos {
    private QrDtos() {}
    public record CreateQrRequest(
            @NotNull(message = "请选择所属群组") Long groupId,
            @NotBlank(message = "标题不能为空") @Size(min = 1, max = 60, message = "标题最多 60 个字符") String title,
            @Size(max = 200, message = "描述最多 200 个字符") String description,
            @NotBlank(message = "请选择二维码类型") String type,
            @Size(max = 5000, message = "内容过长") String content,
            Instant expiresAt) {}
    public record UpdateQrRequest(
            @Size(min = 1, max = 60, message = "标题最多 60 个字符") String title,
            @Size(max = 200, message = "描述最多 200 个字符") String description,
            @Size(max = 5000, message = "内容过长") String content,
            String status,
            Boolean neverExpires,
            Instant expiresAt) {}
    public record QrResponse(Long id, Long groupId, String groupName, Long creatorId, String creatorName, String title, String description, String type, String status, String content, String shareToken, String shareUrl, String qrImageUrl, long scanCount, Instant expiresAt, Instant createdAt, Instant updatedAt) {}
    public record PageResult<T>(List<T> items, long total, int page, int size, int totalPages) {}
}
