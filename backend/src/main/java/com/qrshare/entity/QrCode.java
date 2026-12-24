package com.qrshare.entity;
import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import java.time.Instant;
@Getter @Setter @NoArgsConstructor
@Entity @Table(name = "qr_codes")
public class QrCode {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY) private Long id;
    @ManyToOne(fetch = FetchType.LAZY, optional = false) @JoinColumn(name = "group_id") private ShareGroup group;
    @ManyToOne(fetch = FetchType.LAZY, optional = false) @JoinColumn(name = "creator_id") private User creator;
    @Column(nullable = false, length = 80) private String title;
    @Column(length = 300) private String description;
    @Enumerated(EnumType.STRING) @Column(nullable = false, length = 20) private QrType type;
    @Column(columnDefinition = "text") private String content;
    @Column(name = "share_token", nullable = false, unique = true, length = 32) private String shareToken;
    @Enumerated(EnumType.STRING) @Column(nullable = false, length = 20) private QrStatus status = QrStatus.ACTIVE;
    @Column(name = "scan_count", nullable = false) private long scanCount = 0;
    @Column(name = "expires_at") private Instant expiresAt;
    @Column(name = "created_at", nullable = false) private Instant createdAt;
    @Column(name = "updated_at", nullable = false) private Instant updatedAt;
    @PrePersist void prePersist() { Instant now = Instant.now(); if (createdAt == null) createdAt = now; updatedAt = now; if (status == null) status = QrStatus.ACTIVE; }
    @PreUpdate void preUpdate() { updatedAt = Instant.now(); }
}
