package com.qrshare.service;

import com.qrshare.config.AppProperties;
import com.qrshare.dto.AdminDtos;
import com.qrshare.dto.QrDtos;
import com.qrshare.entity.*;
import com.qrshare.exception.ApiException;
import com.qrshare.repository.*;
import com.qrshare.security.UserPrincipal;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.Sort;
import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.security.SecureRandom;
import java.time.Instant;
import java.util.*;

/** 管理员后台业务：跨群组查看与维护用户、群组、二维码、扫码记录和登录会话。 */
@Slf4j
@Service
@RequiredArgsConstructor
public class AdminService {
    private static final String CODE_ALPHABET = "ABCDEFGHJKLMNPQRSTUVWXYZ23456789";
    private final UserRepository userRepo;
    private final ShareGroupRepository groupRepo;
    private final GroupMemberRepository memberRepo;
    private final QrCodeRepository qrRepo;
    private final ScanRecordRepository scanRepo;
    private final UserSessionRepository sessionRepo;
    private final PasswordEncoder passwordEncoder;
    private final QrCodeService qrCodeService;
    private final FileStorageService fileStorage;
    private final AppProperties props;
    private final SecureRandom random = new SecureRandom();

    // ---------------------------------------------------------------- overview
    @Transactional(readOnly = true)
    public AdminDtos.Overview overview() {
        List<QrCode> allQrs = qrRepo.findAll();
        Map<String, Long> typeCounts = new LinkedHashMap<>();
        typeCounts.put("ALL", 0L);
        for (QrType t : QrType.values()) typeCounts.put(t.name(), 0L);
        Map<String, Long> statusCounts = new LinkedHashMap<>();
        statusCounts.put("ALL", 0L);
        for (QrStatus s : QrStatus.values()) statusCounts.put(s.name(), 0L);
        for (QrCode q : allQrs) {
            typeCounts.merge("ALL", 1L, Long::sum);
            typeCounts.merge(q.getType().name(), 1L, Long::sum);
            statusCounts.merge("ALL", 1L, Long::sum);
            statusCounts.merge(q.getStatus().name(), 1L, Long::sum);
        }
        return new AdminDtos.Overview(
                userRepo.count(), userRepo.countByRole("ADMIN"), groupRepo.count(), qrRepo.count(), scanRepo.count(),
                sessionRepo.count(), sessionRepo.countByExpiresAtAfter(Instant.now()),
                fileStorage.usedBytes(), props.getStorageQuotaBytes(), props.getStorageProvider(), props.getBaseUrl(),
                typeCounts, statusCounts);
    }

    // ------------------------------------------------------------------- users
    private User requireUser(Long id) {
        return userRepo.findById(id).orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "用户不存在或已被删除"));
    }

    private String normalizeRole(String raw) {
        String r = raw == null || raw.isBlank() ? "USER" : raw.trim().toUpperCase(Locale.ROOT);
        if (!r.equals("USER") && !r.equals("ADMIN")) throw new ApiException(HttpStatus.BAD_REQUEST, "角色只能是 USER 或 ADMIN");
        return r;
    }

    private String normalizeEmail(String raw) {
        if (raw == null) return null;
        String e = raw.trim().toLowerCase(Locale.ROOT);
        if (e.isEmpty()) return null;
        if (e.length() > 100) throw new ApiException(HttpStatus.BAD_REQUEST, "邮箱最多 100 个字符");
        return e;
    }

    private AdminDtos.UserView toUserView(User u) {
        long sessions = sessionRepo.countByUserId(u.getId());
        return new AdminDtos.UserView(u.getId(), u.getUsername(), u.getDisplayName(), u.getEmail(), u.getRole(), u.getCreatedAt(),
                groupRepo.countByOwnerId(u.getId()), memberRepo.countByUserId(u.getId()), qrRepo.countByCreatorId(u.getId()), sessions);
    }

    @Transactional(readOnly = true)
    public List<AdminDtos.UserView> listUsers() {
        return userRepo.findAll(Sort.by(Sort.Direction.ASC, "id")).stream().map(this::toUserView).toList();
    }

    @Transactional
    public AdminDtos.UserView createUser(AdminDtos.UserCreateRequest req) {
        String username = req.username().trim().toLowerCase(Locale.ROOT);
        if (!username.matches("^[a-z0-9_]{3,20}$")) throw new ApiException(HttpStatus.BAD_REQUEST, "用户名为 3-20 位字母、数字或下划线");
        if (userRepo.existsByUsername(username)) throw new ApiException(HttpStatus.CONFLICT, "用户名已存在");
        String displayName = req.displayName().trim();
        if (displayName.isEmpty() || displayName.length() > 30) throw new ApiException(HttpStatus.BAD_REQUEST, "昵称需为 1-30 个字符");
        User u = new User();
        u.setUsername(username);
        u.setPasswordHash(passwordEncoder.encode(req.password()));
        u.setDisplayName(displayName);
        u.setEmail(normalizeEmail(req.email()));
        u.setRole(normalizeRole(req.role()));
        userRepo.save(u);
        return toUserView(u);
    }

    @Transactional
    public AdminDtos.UserView updateUser(UserPrincipal me, Long id, AdminDtos.UserUpdateRequest req) {
        User u = requireUser(id);
        boolean revoke = false;
        if (req.displayName() != null) {
            String d = req.displayName().trim();
            if (d.isEmpty() || d.length() > 30) throw new ApiException(HttpStatus.BAD_REQUEST, "昵称需为 1-30 个字符");
            u.setDisplayName(d);
        }
        if (req.email() != null) u.setEmail(normalizeEmail(req.email()));
        if (req.role() != null) {
            String newRole = normalizeRole(req.role());
            if (!newRole.equals(u.getRole())) {
                if (me != null && me.id().equals(u.getId()) && !"ADMIN".equals(newRole)) throw new ApiException(HttpStatus.BAD_REQUEST, "不能取消自己的管理员权限");
                if ("ADMIN".equals(u.getRole()) && newRole.equals("USER") && userRepo.countByRole("ADMIN") <= 1) throw new ApiException(HttpStatus.BAD_REQUEST, "系统至少需要保留一个管理员");
                u.setRole(newRole);
                revoke = true;
            }
        }
        if (req.password() != null) {
            if (req.password().length() < 6) throw new ApiException(HttpStatus.BAD_REQUEST, "密码长度需为 6-64 位");
            u.setPasswordHash(passwordEncoder.encode(req.password()));
            revoke = true;
        }
        userRepo.save(u);
        if (revoke) sessionRepo.deleteSessionsByUserId(u.getId());
        return toUserView(u);
    }

    private static void cleanupImages(FileStorageService storage, Collection<String> urls) {
        for (String url : new LinkedHashSet<>(urls)) {
            if (url == null || url.isBlank()) continue;
            try { storage.deleteByUrl(url); } catch (Exception e) { log.warn("管理员清理图片失败 {}: {}", url, e.getMessage()); }
        }
    }

    /** 删除用户：先处理其群组（级联成员、二维码、扫码）以及其创建的二维码，再删用户本身。 */
    @Transactional
    public void deleteUser(UserPrincipal me, Long id) {
        User u = requireUser(id);
        if (me != null && me.id().equals(u.getId())) throw new ApiException(HttpStatus.BAD_REQUEST, "不能删除当前登录的管理员账号");
        if ("ADMIN".equals(u.getRole()) && userRepo.countByRole("ADMIN") <= 1) throw new ApiException(HttpStatus.BAD_REQUEST, "系统至少需要保留一个管理员");
        List<String> images = new ArrayList<>();
        // 1) 该用户拥有的群组：删除群组，数据库外键级联删除成员、二维码和扫码记录
        List<Long> ownedGroupIds = groupRepo.findAllByOwnerId(id).stream().map(ShareGroup::getId).toList();
        for (Long gid : ownedGroupIds) {
            images.addAll(qrRepo.findImageContentsByGroupId(gid));
            groupRepo.deleteGroupCascade(gid);
        }
        // 2) 该用户在其他群组里创建的二维码（qr_codes.creator_id 无级联），被删群组的二维码已经删掉
        List<QrCode> created = qrRepo.findAllByCreatorId(id);
        for (QrCode q : created) {
            if (q.getType() == QrType.IMAGE) images.add(q.getContent());
            qrRepo.deleteQrCascade(q.getId());
        }
        // 3) 清理成员关系/会话/用户
        userRepo.deleteUserCascade(id);
        cleanupImages(fileStorage, images);
    }

    // ------------------------------------------------------------------ groups
    private ShareGroup requireGroup(Long id) {
        return groupRepo.findById(id).orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "群组不存在或已被删除"));
    }

    private String newInviteCode() {
        for (int attempt = 0; attempt < 20; attempt++) {
            StringBuilder sb = new StringBuilder(8);
            for (int i = 0; i < 8; i++) sb.append(CODE_ALPHABET.charAt(random.nextInt(CODE_ALPHABET.length())));
            String code = sb.toString();
            if (!groupRepo.existsByInviteCode(code)) return code;
        }
        throw new ApiException(HttpStatus.INTERNAL_SERVER_ERROR, "邀请码生成失败，请重试");
    }

    private AdminDtos.GroupView toGroupView(ShareGroup g) {
        List<QrCode> qrs = qrRepo.findAllByGroupIdInOrderByUpdatedAtDesc(List.of(g.getId()));
        long scans = qrs.stream().mapToLong(QrCode::getScanCount).sum();
        User owner = g.getOwner();
        return new AdminDtos.GroupView(g.getId(), g.getName(), g.getDescription(), g.getInviteCode(),
                owner == null ? null : owner.getId(), owner == null ? null : owner.getUsername(), owner == null ? null : owner.getDisplayName(),
                memberRepo.countByGroupId(g.getId()), qrs.size(), scans, g.getCreatedAt());
    }

    @Transactional(readOnly = true)
    public List<AdminDtos.GroupView> listGroups() {
        return groupRepo.findAllByOrderByCreatedAtDesc().stream().map(this::toGroupView).toList();
    }

    @Transactional(readOnly = true)
    public AdminDtos.GroupDetail groupDetail(Long id) {
        ShareGroup g = requireGroup(id);
        AdminDtos.GroupView v = toGroupView(g);
        List<AdminDtos.MemberView> members = memberRepo.findAllByGroupIdOrderByJoinedAtAsc(id).stream()
                .map(m -> new AdminDtos.MemberView(m.getUser().getId(), m.getUser().getUsername(), m.getUser().getDisplayName(), m.getRole().name(), m.getJoinedAt()))
                .toList();
        return new AdminDtos.GroupDetail(v.id(), v.name(), v.description(), v.inviteCode(), v.ownerId(), v.ownerUsername(), v.ownerName(),
                v.memberCount(), v.qrCount(), v.scanTotal(), v.createdAt(), members);
    }

    @Transactional
    public AdminDtos.GroupDetail createGroup(AdminDtos.GroupCreateRequest req) {
        String name = req.name().trim();
        if (name.length() < 2 || name.length() > 40) throw new ApiException(HttpStatus.BAD_REQUEST, "群组名称为 2-40 个字符");
        String desc = req.description() == null ? null : req.description().trim();
        if (desc != null && desc.length() > 200) throw new ApiException(HttpStatus.BAD_REQUEST, "群组简介最多 200 个字符");
        User owner = requireUser(req.ownerId());
        ShareGroup g = new ShareGroup();
        g.setName(name);
        g.setDescription(desc == null || desc.isEmpty() ? null : desc);
        g.setInviteCode(newInviteCode());
        g.setOwner(owner);
        groupRepo.save(g);
        GroupMember gm = new GroupMember();
        gm.setGroup(g); gm.setUser(owner); gm.setRole(MemberRole.OWNER);
        memberRepo.save(gm);
        qrCodeService.createInviteQr(g, owner);
        return groupDetail(g.getId());
    }

    @Transactional
    public AdminDtos.GroupDetail updateGroup(Long id, AdminDtos.GroupUpdateRequest req) {
        ShareGroup g = requireGroup(id);
        String name = req.name().trim();
        if (name.length() < 2 || name.length() > 40) throw new ApiException(HttpStatus.BAD_REQUEST, "群组名称为 2-40 个字符");
        String desc = req.description() == null ? null : req.description().trim();
        if (desc != null && desc.length() > 200) throw new ApiException(HttpStatus.BAD_REQUEST, "群组简介最多 200 个字符");
        g.setName(name);
        g.setDescription(desc == null || desc.isEmpty() ? null : desc);
        if (req.ownerId() != null && (g.getOwner() == null || !req.ownerId().equals(g.getOwner().getId()))) {
            User newOwner = requireUser(req.ownerId());
            List<GroupMember> members = memberRepo.findAllByGroupIdOrderByJoinedAtAsc(id);
            GroupMember target = null;
            for (GroupMember m : members) {
                if (m.getUser().getId().equals(newOwner.getId())) target = m;
                else if (m.getRole() == MemberRole.OWNER) { m.setRole(MemberRole.MEMBER); memberRepo.save(m); }
            }
            if (target == null) {
                target = new GroupMember();
                target.setGroup(g); target.setUser(newOwner);
            }
            target.setRole(MemberRole.OWNER);
            memberRepo.save(target);
            g.setOwner(newOwner);
        }
        groupRepo.save(g);
        return groupDetail(id);
    }

    @Transactional
    public void deleteGroup(Long id) {
        ShareGroup g = requireGroup(id);
        List<String> images = new ArrayList<>(qrRepo.findImageContentsByGroupId(id));
        groupRepo.deleteGroupCascade(g.getId());
        cleanupImages(fileStorage, images);
    }

    // --------------------------------------------------------------- QR codes
    @Transactional(readOnly = true)
    public List<QrDtos.QrResponse> listQrCodes() {
        return qrRepo.findAllByOrderByUpdatedAtDesc().stream().map(qrCodeService::toResponse).toList();
    }

    @Transactional(readOnly = true)
    public QrDtos.QrResponse getQrCode(Long id) {
        QrCode q = qrRepo.findById(id).orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "二维码不存在或已被删除"));
        return qrCodeService.toResponse(q);
    }

    @Transactional
    public QrDtos.QrResponse createQrCode(QrDtos.CreateQrRequest req) { return qrCodeService.createAsAdmin(req); }

    @Transactional
    public QrDtos.QrResponse updateQrCode(Long id, QrDtos.UpdateQrRequest req) { return qrCodeService.updateAsAdmin(id, req); }

    @Transactional
    public void deleteQrCode(Long id) { qrCodeService.deleteAsAdmin(id); }

    // ------------------------------------------------------- scans & sessions
    @Transactional(readOnly = true)
    public List<AdminDtos.ScanView> listScans() {
        return scanRepo.findAllWithDetails().stream()
                .map(s -> new AdminDtos.ScanView(s.getId(), s.getQrCode().getId(), s.getQrCode().getTitle(), s.getQrCode().getType().name(),
                        s.getQrCode().getGroup().getId(), s.getQrCode().getGroup().getName(), s.getScannedAt(), s.getIpAddress(), s.getUserAgent()))
                .toList();
    }

    @Transactional(readOnly = true)
    public List<AdminDtos.SessionView> listSessions() {
        Instant now = Instant.now();
        return sessionRepo.findAllByOrderByCreatedAtDesc().stream()
                .map(s -> new AdminDtos.SessionView(s.getId(), s.getUser().getId(), s.getUser().getUsername(), s.getUser().getDisplayName(),
                        s.getCreatedAt(), s.getExpiresAt(), s.getExpiresAt() != null && s.getExpiresAt().isAfter(now)))
                .toList();
    }

    @Transactional
    public void revokeSession(Long id) {
        UserSession s = sessionRepo.findById(id).orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "会话不存在或已失效"));
        sessionRepo.delete(s);
    }
}
