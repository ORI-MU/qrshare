package com.qrshare.dto;
import java.time.Instant;
public final class PublicDtos {
    private PublicDtos() {}
    public record PublicShareResponse(String type, String title, String description, String groupName, String groupDescription, String creatorName, long memberCount, String content, String imageUrl, String inviteCode, String shareToken, String shareUrl, long scanCount, Instant expiresAt, Instant createdAt, boolean alreadyMember) {}
    public record ScanResponse(long scanCount) {}
    public record FileUploadResponse(String url, long size) {}
}
