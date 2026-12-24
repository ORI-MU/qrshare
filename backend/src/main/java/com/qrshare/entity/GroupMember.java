package com.qrshare.entity;
import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import java.time.Instant;
@Getter @Setter @NoArgsConstructor
@Entity @Table(name = "group_members", uniqueConstraints = @UniqueConstraint(columnNames = {"group_id", "user_id"}))
public class GroupMember {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY) private Long id;
    @ManyToOne(fetch = FetchType.LAZY, optional = false) @JoinColumn(name = "group_id") private ShareGroup group;
    @ManyToOne(fetch = FetchType.LAZY, optional = false) @JoinColumn(name = "user_id") private User user;
    @Enumerated(EnumType.STRING) @Column(nullable = false, length = 20) private MemberRole role = MemberRole.MEMBER;
    @Column(name = "joined_at", nullable = false) private Instant joinedAt;
    @PrePersist void prePersist() { if (joinedAt == null) joinedAt = Instant.now(); if (role == null) role = MemberRole.MEMBER; }
}
