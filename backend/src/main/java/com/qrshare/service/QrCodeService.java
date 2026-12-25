package com.qrshare.service;
import com.qrshare.config.AppProperties;
import com.qrshare.dto.DashboardStatsResponse;
import com.qrshare.dto.PublicDtos;
import com.qrshare.dto.QrDtos;
import com.qrshare.entity.*;
import com.qrshare.exception.ApiException;
import com.qrshare.repository.*;
import com.qrshare.security.UserPrincipal;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import java.net.URI;
import java.security.SecureRandom;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.*;
@Service
public class QrCodeService {
    private static final String TOKEN_ALPHABET = "ABCDEFGHJKLMNPQRSTUVWXYZabcdefghijkmnpqrstuvwxyz23456789";
    private final QrCodeRepository qrRepo;
    private final ShareGroupRepository groupRepo;
    private final GroupMemberRepository memberRepo;
    private final ScanRecordRepository scanRepo;
    private final UserRepository userRepo;
    private final QrImageService qrImage;
    private final FileStorageService fileStorage;
    private final AppProperties props;
    private final SecureRandom random = new SecureRandom();
    public QrCodeService(QrCodeRepository qrRepo, ShareGroupRepository groupRepo, GroupMemberRepository memberRepo, ScanRecordRepository scanRepo, UserRepository userRepo, QrImageService qrImage, FileStorageService fileStorage, AppProperties props) {
        this.qrRepo = qrRepo; this.groupRepo = groupRepo; this.memberRepo = memberRepo; this.scanRepo = scanRepo; this.userRepo = userRepo; this.qrImage = qrImage; this.fileStorage = fileStorage; this.props = props;
    }
    public String newShareToken() {
        for (int i = 0; i < 10; i++) {
            StringBuilder sb = new StringBuilder();
            for (int j = 0; j < 12; j++) sb.append(TOKEN_ALPHABET.charAt(random.nextInt(TOKEN_ALPHABET.length())));
            String token = sb.toString();
            if (!qrRepo.existsByShareToken(token)) return token;
        }
        throw new IllegalStateException("无法生成唯一分享码");
    }
    private String base() {
        String base = props.getBaseUrl() == null ? "" : props.getBaseUrl().trim();
        while (base.endsWith("/")) base = base.substring(0, base.length() - 1);
        return base;
    }
    public QrDtos.QrResponse toResponse(QrCode q) {
        String base = base();
        String shareUrl = base + "/s/" + q.getShareToken();
        String qrImageUrl = base + "/api/public/qr/" + q.getShareToken() + "/image";
        return new QrDtos.QrResponse(q.getId(), q.getGroup().getId(), q.getGroup().getName(), q.getCreator().getId(), q.getCreator().getDisplayName(), q.getTitle(), q.getDescription(), q.getType().name(), q.getStatus().name(), q.getContent(), q.getShareToken(), shareUrl, qrImageUrl, q.getScanCount(), q.getExpiresAt(), q.getCreatedAt(), q.getUpdatedAt());
    }
    private QrType parseType(String raw) {
        if (raw == null) throw new ApiException(HttpStatus.BAD_REQUEST, "请选择二维码类型");
        try { return QrType.valueOf(raw.trim().toUpperCase()); } catch (IllegalArgumentException e) { throw new ApiException(HttpStatus.BAD_REQUEST, "不支持的二维码类型"); }
    }
    private String normalizeContent(QrType type, String raw) {
        if (type == QrType.INVITE) throw new ApiException(HttpStatus.BAD_REQUEST, "群组邀请二维码由系统自动生成");
        String content = raw == null ? "" : raw.trim();
        if (type == QrType.LINK) {
            if (content.isEmpty()) throw new ApiException(HttpStatus.BAD_REQUEST, "请填写链接地址");
            try {
                URI uri = new URI(content);
                String scheme = uri.getScheme();
                if (scheme == null || !(scheme.equalsIgnoreCase("http") || scheme.equalsIgnoreCase("https")) || uri.getHost() == null) throw new ApiException(HttpStatus.BAD_REQUEST, "链接需要以 http:// 或 https:// 开头");
            } catch (ApiException e) { throw e; } catch (Exception e) { throw new ApiException(HttpStatus.BAD_REQUEST, "链接格式不正确"); }
            if (content.length() > 2000) throw new ApiException(HttpStatus.BAD_REQUEST, "链接过长");
        } else if (type == QrType.TEXT) {
            if (content.isEmpty()) throw new ApiException(HttpStatus.BAD_REQUEST, "请填写文本内容");
            if (content.length() > 5000) throw new ApiException(HttpStatus.BAD_REQUEST, "文本内容不能超过 5000 个字符");
        } else if (type == QrType.IMAGE) {
            if (content.isEmpty()) throw new ApiException(HttpStatus.BAD_REQUEST, "请先上传图片");
            if (!(content.startsWith("/uploads/") || content.startsWith("http://") || content.startsWith("https://"))) throw new ApiException(HttpStatus.BAD_REQUEST, "图片地址不正确，请重新上传");
        }
        return content;
    }
    private Instant validExpiry(Instant expiresAt) {
        if (expiresAt != null && !expiresAt.isAfter(Instant.now())) throw new ApiException(HttpStatus.BAD_REQUEST, "过期时间需要晚于当前时间");
        return expiresAt;
    }
    private GroupMember requireMember(Long groupId, Long userId) {
        return memberRepo.findByGroupIdAndUserId(groupId, userId).orElseThrow(() -> new ApiException(HttpStatus.FORBIDDEN, "你不是该群组的成员，无法查看或操作"));
    }
    private void requireCanManage(QrCode q, UserPrincipal me) {
        GroupMember gm = requireMember(q.getGroup().getId(), me.id());
        boolean isOwner = gm.getRole() == MemberRole.OWNER;
        boolean isCreator = Objects.equals(q.getCreator().getId(), me.id());
        if (!isOwner && !isCreator) throw new ApiException(HttpStatus.FORBIDDEN, "只有二维码创建者或群主可以修改、删除");
    }
    @Transactional
    public QrCode createInviteQr(ShareGroup group, User owner) {
        QrCode q = new QrCode();
        q.setGroup(group);
        q.setCreator(owner);
        q.setTitle("新成员邀请");
        q.setDescription("扫码加入「" + group.getName() + "」");
        q.setType(QrType.INVITE);
        q.setContent(group.getInviteCode());
        q.setShareToken(newShareToken());
        q.setStatus(QrStatus.ACTIVE);
        q.setScanCount(0);
        q.setExpiresAt(null);
        return qrRepo.save(q);
    }
    @Transactional(readOnly = true)
    public QrDtos.PageResult<QrDtos.QrResponse> list(UserPrincipal me, Long groupId, String type, String keyword, String sort, int page, int size) {
        List<GroupMember> memberships = memberRepo.findAllByUserId(me.id());
        List<Long> ids;
        if (groupId != null) {
            if (memberships.stream().noneMatch(m -> m.getGroup().getId().equals(groupId))) throw new ApiException(HttpStatus.FORBIDDEN, "你不是该群组的成员");
            ids = List.of(groupId);
        } else {
            ids = memberships.stream().map(m -> m.getGroup().getId()).distinct().toList();
        }
        int p = Math.max(page, 0);
        int s = Math.min(Math.max(size, 1), 48);
        if (ids.isEmpty()) return new QrDtos.PageResult<>(List.of(), 0, p, s, 0);
        List<QrCode> all = qrRepo.findAllByGroupIdInOrderByUpdatedAtDesc(ids);
        QrType typeFilter = (type != null && !type.isBlank() && !"ALL".equalsIgnoreCase(type)) ? parseType(type) : null;
        String kw = keyword == null ? "" : keyword.trim().toLowerCase();
        List<QrCode> filtered = new ArrayList<>();
        for (QrCode q : all) {
            if (typeFilter != null && q.getType() != typeFilter) continue;
            if (!kw.isEmpty()) {
                String hay = ((q.getTitle() == null ? "" : q.getTitle()) + " " + (q.getDescription() == null ? "" : q.getDescription()) + " " + q.getGroup().getName()).toLowerCase();
                if (!hay.contains(kw)) continue;
            }
            filtered.add(q);
        }
        if ("scans".equalsIgnoreCase(sort)) {
            filtered.sort(Comparator.comparingLong(QrCode::getScanCount).reversed().thenComparing(QrCode::getUpdatedAt, Comparator.reverseOrder()));
        } else if ("created".equalsIgnoreCase(sort)) {
            filtered.sort(Comparator.comparing(QrCode::getCreatedAt).reversed());
        }
        long total = filtered.size();
        int totalPages = (int) Math.ceil(total / (double) s);
        List<QrDtos.QrResponse> items = filtered.stream().skip((long) p * s).limit(s).map(this::toResponse).toList();
        return new QrDtos.PageResult<>(items, total, p, s, totalPages);
    }
    @Transactional(readOnly = true)
    public QrDtos.QrResponse get(UserPrincipal me, Long id) {
        QrCode q = qrRepo.findById(id).orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "二维码不存在或已被删除"));
        requireMember(q.getGroup().getId(), me.id());
        return toResponse(q);
    }
    @Transactional
    public QrDtos.QrResponse create(UserPrincipal me, QrDtos.CreateQrRequest req) {
        ShareGroup group = groupRepo.findById(req.groupId()).orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "所选群组不存在"));
        requireMember(group.getId(), me.id());
        QrType type = parseType(req.type());
        String title = req.title() == null ? "" : req.title().trim();
        if (title.isEmpty()) throw new ApiException(HttpStatus.BAD_REQUEST, "标题不能为空");
        if (title.length() > 60) throw new ApiException(HttpStatus.BAD_REQUEST, "标题最多 60 个字符");
        String content = normalizeContent(type, req.content());
        String desc = req.description() == null ? null : req.description().trim();
        if (desc != null && desc.isEmpty()) desc = null;
        if (desc != null && desc.length() > 200) throw new ApiException(HttpStatus.BAD_REQUEST, "描述最多 200 个字符");
        User meUser = userRepo.findById(me.id()).orElseThrow(() -> new ApiException(HttpStatus.UNAUTHORIZED, "账号不存在"));
        QrCode q = new QrCode();
        q.setGroup(group); q.setCreator(meUser); q.setTitle(title); q.setDescription(desc); q.setType(type); q.setContent(content);
        q.setShareToken(newShareToken()); q.setStatus(QrStatus.ACTIVE); q.setScanCount(0); q.setExpiresAt(validExpiry(req.expiresAt()));
        qrRepo.save(q);
        return toResponse(q);
    }
    @Transactional
    public QrDtos.QrResponse update(UserPrincipal me, Long id, QrDtos.UpdateQrRequest req) {
        QrCode q = qrRepo.findById(id).orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "二维码不存在或已被删除"));
        requireCanManage(q, me);
        if (req.title() != null) { String t = req.title().trim(); if (t.isEmpty()) throw new ApiException(HttpStatus.BAD_REQUEST, "标题不能为空"); if (t.length() > 60) throw new ApiException(HttpStatus.BAD_REQUEST, "标题最多 60 个字符"); q.setTitle(t); }
        if (req.description() != null) { String d = req.description().trim(); if (d.length() > 200) throw new ApiException(HttpStatus.BAD_REQUEST, "描述最多 200 个字符"); q.setDescription(d.isEmpty() ? null : d); }
        if (req.content() != null) {
            if (q.getType() == QrType.INVITE) throw new ApiException(HttpStatus.BAD_REQUEST, "群组邀请二维码由系统自动生成，不能修改内容");
            String newContent = normalizeContent(q.getType(), req.content());
            if (q.getType() == QrType.IMAGE && !newContent.equals(q.getContent())) {
                String old = q.getContent();
                q.setContent(newContent);
                fileStorage.deleteByUrl(old);
            } else { q.setContent(newContent); }
        }
        if (req.status() != null) {
            QrStatus st; try { st = QrStatus.valueOf(req.status().trim().toUpperCase()); } catch (IllegalArgumentException e) { throw new ApiException(HttpStatus.BAD_REQUEST, "不支持的二维码状态"); }
            if (q.getType() == QrType.INVITE && st == QrStatus.DISABLED) throw new ApiException(HttpStatus.BAD_REQUEST, "群组邀请二维码不能停用");
            q.setStatus(st);
        }
        if (Boolean.TRUE.equals(req.neverExpires())) q.setExpiresAt(null);
        else if (req.expiresAt() != null) q.setExpiresAt(validExpiry(req.expiresAt()));
        qrRepo.save(q);
        return toResponse(q);
    }
    @Transactional
    public void delete(UserPrincipal me, Long id) {
        QrCode q = qrRepo.findById(id).orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "二维码不存在或已被删除"));
        requireCanManage(q, me);
        if (q.getType() == QrType.INVITE) throw new ApiException(HttpStatus.BAD_REQUEST, "群组邀请二维码是群组保留的邀请入口，不能删除");
        String content = q.getContent();
        QrType type = q.getType();
        qrRepo.delete(q);
        if (type == QrType.IMAGE) fileStorage.deleteByUrl(content);
    }
    /** 管理员可跨群组新建二维码；创建者记为群主，邀请二维码仍由系统在创建群组时自动生成。 */
    @Transactional
    public QrDtos.QrResponse createAsAdmin(QrDtos.CreateQrRequest req) {
        ShareGroup group = groupRepo.findById(req.groupId()).orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "所选群组不存在"));
        QrType type = parseType(req.type());
        if (type == QrType.INVITE) throw new ApiException(HttpStatus.BAD_REQUEST, "群组邀请二维码由系统自动生成");
        String title = req.title() == null ? "" : req.title().trim();
        if (title.isEmpty()) throw new ApiException(HttpStatus.BAD_REQUEST, "标题不能为空");
        if (title.length() > 60) throw new ApiException(HttpStatus.BAD_REQUEST, "标题最多 60 个字符");
        String content = normalizeContent(type, req.content());
        String desc = req.description() == null ? null : req.description().trim();
        if (desc != null && desc.isEmpty()) desc = null;
        if (desc != null && desc.length() > 200) throw new ApiException(HttpStatus.BAD_REQUEST, "描述最多 200 个字符");
        QrCode q = new QrCode();
        q.setGroup(group); q.setCreator(group.getOwner()); q.setTitle(title); q.setDescription(desc); q.setType(type); q.setContent(content);
        q.setShareToken(newShareToken()); q.setStatus(QrStatus.ACTIVE); q.setScanCount(0); q.setExpiresAt(validExpiry(req.expiresAt()));
        qrRepo.save(q);
        return toResponse(q);
    }
    /** 管理员可修改任意二维码；仍保留“邀请二维码不能修改内容/停用”的业务约束。 */
    @Transactional
    public QrDtos.QrResponse updateAsAdmin(Long id, QrDtos.UpdateQrRequest req) {
        QrCode q = qrRepo.findById(id).orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "二维码不存在或已被删除"));
        if (req.title() != null) { String t = req.title().trim(); if (t.isEmpty()) throw new ApiException(HttpStatus.BAD_REQUEST, "标题不能为空"); if (t.length() > 60) throw new ApiException(HttpStatus.BAD_REQUEST, "标题最多 60 个字符"); q.setTitle(t); }
        if (req.description() != null) { String d = req.description().trim(); if (d.length() > 200) throw new ApiException(HttpStatus.BAD_REQUEST, "描述最多 200 个字符"); q.setDescription(d.isEmpty() ? null : d); }
        if (req.content() != null) {
            if (q.getType() == QrType.INVITE) throw new ApiException(HttpStatus.BAD_REQUEST, "群组邀请二维码由系统自动生成，不能修改内容");
            String newContent = normalizeContent(q.getType(), req.content());
            if (q.getType() == QrType.IMAGE && !newContent.equals(q.getContent())) {
                String old = q.getContent();
                q.setContent(newContent);
                fileStorage.deleteByUrl(old);
            } else { q.setContent(newContent); }
        }
        if (req.status() != null) {
            QrStatus st; try { st = QrStatus.valueOf(req.status().trim().toUpperCase()); } catch (IllegalArgumentException e) { throw new ApiException(HttpStatus.BAD_REQUEST, "不支持的二维码状态"); }
            if (q.getType() == QrType.INVITE && st == QrStatus.DISABLED) throw new ApiException(HttpStatus.BAD_REQUEST, "群组邀请二维码不能停用");
            q.setStatus(st);
        }
        if (Boolean.TRUE.equals(req.neverExpires())) q.setExpiresAt(null);
        else if (req.expiresAt() != null) q.setExpiresAt(validExpiry(req.expiresAt()));
        qrRepo.save(q);
        return toResponse(q);
    }
    /** 管理员可删除任意非邀请二维码，并同步清理对应的上传图片。 */
    @Transactional
    public void deleteAsAdmin(Long id) {
        QrCode q = qrRepo.findById(id).orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "二维码不存在或已被删除"));
        if (q.getType() == QrType.INVITE) throw new ApiException(HttpStatus.BAD_REQUEST, "群组邀请二维码是群组保留的邀请入口，不能删除");
        String content = q.getContent();
        QrType type = q.getType();
        qrRepo.delete(q);
        if (type == QrType.IMAGE) fileStorage.deleteByUrl(content);
    }
    private void ensureAvailable(QrCode q) {
        if (q.getStatus() != QrStatus.ACTIVE) throw new ApiException(HttpStatus.GONE, "该二维码已停用");
        if (q.getExpiresAt() != null && !q.getExpiresAt().isAfter(Instant.now())) throw new ApiException(HttpStatus.GONE, "该二维码已过期");
    }
    @Transactional(readOnly = true)
    public PublicDtos.PublicShareResponse publicShare(String token, UserPrincipal me) {
        QrCode q = qrRepo.findByShareToken(token).orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "二维码不存在或链接已失效"));
        ensureAvailable(q);
        ShareGroup g = q.getGroup();
        long members = memberRepo.countByGroupId(g.getId());
        boolean already = me != null && memberRepo.existsByGroupIdAndUserId(g.getId(), me.id());
        String content = q.getType() == QrType.INVITE ? g.getInviteCode() : q.getContent();
        String imageUrl = q.getType() == QrType.IMAGE ? q.getContent() : null;
        return new PublicDtos.PublicShareResponse(q.getType().name(), q.getTitle(), q.getDescription(), g.getName(), g.getDescription(), q.getCreator().getDisplayName(), members, content, imageUrl, g.getInviteCode(), q.getShareToken(), base() + "/s/" + token, q.getScanCount(), q.getExpiresAt(), q.getCreatedAt(), already);
    }
    @Transactional
    public long recordScan(String token, String ip, String userAgent) {
        QrCode q = qrRepo.findByShareTokenForUpdate(token).orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "二维码不存在或链接已失效"));
        ensureAvailable(q);
        q.setScanCount(q.getScanCount() + 1);
        qrRepo.save(q);
        ScanRecord r = new ScanRecord();
        r.setQrCode(q); r.setScannedAt(Instant.now());
        r.setIpAddress(truncate(ip, 64)); r.setUserAgent(truncate(userAgent, 255));
        scanRepo.save(r);
        return q.getScanCount();
    }
    private static String truncate(String s, int max) { if (s == null) return null; return s.length() <= max ? s : s.substring(0, max); }
    @Transactional(readOnly = true)
    public byte[] qrPng(String token, int size) {
        QrCode q = qrRepo.findByShareToken(token).orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "二维码不存在或链接已失效"));
        // 工作台、二维码库与管理后台需要为停用或已过期的二维码继续展示缩略图；
        // 二维码是否可公开访问、可扫码仍由 publicShare / recordScan 中的 ensureAvailable 校验。
        return qrImage.png(token, size);
    }
    @Transactional(readOnly = true)
    public DashboardStatsResponse stats(UserPrincipal me, Long groupId) {
        List<GroupMember> memberships = memberRepo.findAllByUserId(me.id());
        List<Long> allIds = memberships.stream().map(m -> m.getGroup().getId()).distinct().toList();
        List<Long> ids = allIds;
        if (groupId != null) {
            if (!allIds.contains(groupId)) throw new ApiException(HttpStatus.FORBIDDEN, "你不是该群组的成员");
            ids = List.of(groupId);
        }
        List<QrCode> qrs = ids.isEmpty() ? List.of() : qrRepo.findAllByGroupIdInOrderByUpdatedAtDesc(ids);
        long totalScans = qrs.stream().mapToLong(QrCode::getScanCount).sum();
        Map<String, Long> typeCounts = new LinkedHashMap<>();
        typeCounts.put("ALL", (long) qrs.size());
        for (QrType t : QrType.values()) typeCounts.put(t.name(), qrs.stream().filter(q -> q.getType() == t).count());
        Instant startOfDay = LocalDate.now(ZoneId.systemDefault()).atStartOfDay(ZoneId.systemDefault()).toInstant();
        long scansToday = ids.isEmpty() ? 0 : scanRepo.countInGroupsSince(ids, startOfDay);
        return new DashboardStatsResponse(allIds.size(), qrs.size(), totalScans, scansToday, fileStorage.usedBytes(), props.getStorageQuotaBytes(), typeCounts);
    }
}
