package com.qrshare.service;
import com.qrshare.dto.GroupDtos;
import com.qrshare.entity.*;
import com.qrshare.exception.ApiException;
import com.qrshare.repository.*;
import com.qrshare.security.UserPrincipal;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import java.security.SecureRandom;
import java.time.Instant;
import java.util.*;
@Service
public class GroupService {
    private static final String CODE_ALPHABET = "ABCDEFGHJKLMNPQRSTUVWXYZ23456789";
    private final ShareGroupRepository groupRepo;
    private final GroupMemberRepository memberRepo;
    private final QrCodeRepository qrRepo;
    private final UserRepository userRepo;
    private final QrCodeService qrCodeService;
    private final FileStorageService fileStorage;
    private final SecureRandom random = new SecureRandom();
    public GroupService(ShareGroupRepository groupRepo, GroupMemberRepository memberRepo, QrCodeRepository qrRepo, UserRepository userRepo, QrCodeService qrCodeService, FileStorageService fileStorage) {
        this.groupRepo = groupRepo; this.memberRepo = memberRepo; this.qrRepo = qrRepo; this.userRepo = userRepo; this.qrCodeService = qrCodeService; this.fileStorage = fileStorage;
    }
    private String newInviteCode() {
        for (int i = 0; i < 20; i++) {
            StringBuilder sb = new StringBuilder();
            for (int j = 0; j < 8; j++) sb.append(CODE_ALPHABET.charAt(random.nextInt(CODE_ALPHABET.length())));
            String code = sb.toString();
            if (!groupRepo.existsByInviteCode(code)) return code;
        }
        throw new IllegalStateException("无法生成唯一邀请码");
    }
    private GroupMember requireMember(Long groupId, Long userId) {
        return memberRepo.findByGroupIdAndUserId(groupId, userId).orElseThrow(() -> new ApiException(HttpStatus.FORBIDDEN, "你不是该群组的成员，无法查看或操作"));
    }
    private ShareGroup requireGroup(Long groupId) { return groupRepo.findById(groupId).orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "群组不存在或已被删除")); }
    private GroupDtos.GroupSummary summary(ShareGroup g, MemberRole role) {
        return new GroupDtos.GroupSummary(g.getId(), g.getName(), g.getDescription(), g.getInviteCode(), role.name(), memberRepo.countByGroupId(g.getId()), qrRepo.countByGroupId(g.getId()), g.getOwner().getDisplayName(), g.getCreatedAt());
    }
    private GroupDtos.GroupDetail detail(ShareGroup g, MemberRole role) {
        List<GroupDtos.MemberResponse> members = memberRepo.findAllByGroupIdOrderByJoinedAtAsc(g.getId()).stream()
                .map(m -> new GroupDtos.MemberResponse(m.getUser().getId(), m.getUser().getUsername(), m.getUser().getDisplayName(), m.getRole().name(), m.getJoinedAt())).toList();
        return new GroupDtos.GroupDetail(g.getId(), g.getName(), g.getDescription(), g.getInviteCode(), role.name(), members.size(), qrRepo.countByGroupId(g.getId()), g.getOwner().getDisplayName(), g.getCreatedAt(), members);
    }
    @Transactional(readOnly = true)
    public List<GroupDtos.GroupSummary> listMyGroups(UserPrincipal me) {
        return memberRepo.findAllByUserId(me.id()).stream()
                .sorted(Comparator.comparing(GroupMember::getJoinedAt))
                .map(m -> summary(m.getGroup(), m.getRole())).toList();
    }
    @Transactional
    public GroupDtos.GroupSummary create(UserPrincipal me, GroupDtos.CreateGroupRequest req) {
        String name = req.name().trim();
        String desc = req.description() == null ? null : req.description().trim(); if (desc != null && desc.isEmpty()) desc = null;
        User owner = userRepo.findById(me.id()).orElseThrow(() -> new ApiException(HttpStatus.UNAUTHORIZED, "账号不存在"));
        ShareGroup g = new ShareGroup(); g.setName(name); g.setDescription(desc); g.setOwner(owner); g.setInviteCode(newInviteCode()); g.setCreatedAt(Instant.now());
        groupRepo.save(g);
        GroupMember gm = new GroupMember(); gm.setGroup(g); gm.setUser(owner); gm.setRole(MemberRole.OWNER); gm.setJoinedAt(Instant.now()); memberRepo.save(gm);
        qrCodeService.createInviteQr(g, owner);
        return summary(g, MemberRole.OWNER);
    }
    @Transactional(readOnly = true)
    public GroupDtos.GroupDetail detail(UserPrincipal me, Long groupId) {
        ShareGroup g = requireGroup(groupId);
        GroupMember gm = requireMember(groupId, me.id());
        return detail(g, gm.getRole());
    }
    @Transactional
    public GroupDtos.GroupDetail update(UserPrincipal me, Long groupId, GroupDtos.UpdateGroupRequest req) {
        ShareGroup g = requireGroup(groupId);
        GroupMember gm = requireMember(groupId, me.id());
        if (gm.getRole() != MemberRole.OWNER) throw new ApiException(HttpStatus.FORBIDDEN, "只有群主可以修改群组资料");
        g.setName(req.name().trim());
        String desc = req.description() == null ? null : req.description().trim(); g.setDescription(desc == null || desc.isEmpty() ? null : desc);
        groupRepo.save(g);
        return detail(g, MemberRole.OWNER);
    }
    @Transactional
    public GroupDtos.GroupDetail removeMember(UserPrincipal me, Long groupId, Long userId) {
        ShareGroup g = requireGroup(groupId);
        GroupMember gm = requireMember(groupId, me.id());
        if (gm.getRole() != MemberRole.OWNER) throw new ApiException(HttpStatus.FORBIDDEN, "只有群主可以移除成员");
        GroupMember target = memberRepo.findByGroupIdAndUserId(groupId, userId).orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "该成员不在群组中"));
        if (target.getRole() == MemberRole.OWNER || Objects.equals(g.getOwner().getId(), userId)) throw new ApiException(HttpStatus.BAD_REQUEST, "群主不能被移除");
        memberRepo.deleteMembership(groupId, userId);
        return detail(g, MemberRole.OWNER);
    }
    @Transactional
    public void delete(UserPrincipal me, Long groupId) {
        ShareGroup g = requireGroup(groupId);
        GroupMember gm = requireMember(groupId, me.id());
        if (gm.getRole() != MemberRole.OWNER) throw new ApiException(HttpStatus.FORBIDDEN, "只有群主可以删除群组");
        List<String> imageUrls = qrRepo.findImageContentsByGroupId(groupId);
        if (groupRepo.deleteGroupCascade(groupId) == 0) throw new ApiException(HttpStatus.NOT_FOUND, "群组不存在或已被删除");
        for (String url : imageUrls) {
            if (url != null && !url.isBlank()) fileStorage.deleteByUrl(url);
        }
    }
    @Transactional
    public GroupDtos.GroupSummary join(UserPrincipal me, GroupDtos.JoinGroupRequest req) {
        String raw = req.code().trim();
        ShareGroup group = null;
        if (raw.contains("/s/")) {
            String token = raw.substring(raw.indexOf("/s/") + 3);
            int cut = token.length();
            for (char c : new char[]{'?', '#', '/'}) { int idx = token.indexOf(c); if (idx >= 0 && idx < cut) cut = idx; }
            token = token.substring(0, cut);
            QrCode qr = qrRepo.findByShareToken(token).orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "邀请链接无效或已失效"));
            if (qr.getType() != QrType.INVITE) throw new ApiException(HttpStatus.BAD_REQUEST, "这个二维码不是群组邀请二维码");
            if (qr.getStatus() != QrStatus.ACTIVE) throw new ApiException(HttpStatus.GONE, "该邀请二维码已停用");
            if (qr.getExpiresAt() != null && !qr.getExpiresAt().isAfter(Instant.now())) throw new ApiException(HttpStatus.GONE, "该邀请二维码已过期");
            group = qr.getGroup();
        } else {
            String code = raw.toUpperCase(Locale.ROOT);
            Optional<ShareGroup> byCode = groupRepo.findByInviteCode(code);
            if (byCode.isPresent()) { group = byCode.get(); }
            else {
                Optional<QrCode> byToken = qrRepo.findByShareToken(raw);
                if (byToken.isPresent() && byToken.get().getType() == QrType.INVITE) {
                    QrCode qr = byToken.get();
                    if (qr.getStatus() != QrStatus.ACTIVE) throw new ApiException(HttpStatus.GONE, "该邀请二维码已停用");
                    if (qr.getExpiresAt() != null && !qr.getExpiresAt().isAfter(Instant.now())) throw new ApiException(HttpStatus.GONE, "该邀请二维码已过期");
                    group = qr.getGroup();
                }
            }
            if (group == null) throw new ApiException(HttpStatus.NOT_FOUND, "邀请码或邀请链接无效，请核对后再试");
        }
        Optional<GroupMember> existing = memberRepo.findByGroupIdAndUserId(group.getId(), me.id());
        if (existing.isPresent()) return summary(group, existing.get().getRole());
        User user = userRepo.findById(me.id()).orElseThrow(() -> new ApiException(HttpStatus.UNAUTHORIZED, "账号不存在"));
        GroupMember gm = new GroupMember(); gm.setGroup(group); gm.setUser(user); gm.setRole(MemberRole.MEMBER); gm.setJoinedAt(Instant.now()); memberRepo.save(gm);
        return summary(group, MemberRole.MEMBER);
    }
}
