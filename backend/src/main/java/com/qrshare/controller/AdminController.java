package com.qrshare.controller;

import com.qrshare.dto.AdminDtos;
import com.qrshare.dto.QrDtos;
import com.qrshare.security.UserPrincipal;
import com.qrshare.service.AdminService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

/** 管理员后台接口；访问控制由 SecurityConfig 的 /api/admin/** -> ROLE_ADMIN 统一拦截。 */
@RestController
@RequestMapping("/api/admin")
@RequiredArgsConstructor
public class AdminController {
    private final AdminService adminService;

    @GetMapping("/overview")
    public AdminDtos.Overview overview() { return adminService.overview(); }

    @GetMapping("/users")
    public List<AdminDtos.UserView> users() { return adminService.listUsers(); }

    @PostMapping("/users")
    @ResponseStatus(HttpStatus.CREATED)
    public AdminDtos.UserView createUser(@Valid @RequestBody AdminDtos.UserCreateRequest req) { return adminService.createUser(req); }

    @PutMapping("/users/{id}")
    public AdminDtos.UserView updateUser(@AuthenticationPrincipal UserPrincipal me, @PathVariable Long id, @Valid @RequestBody AdminDtos.UserUpdateRequest req) {
        return adminService.updateUser(me, id, req);
    }

    @DeleteMapping("/users/{id}")
    public Map<String, String> deleteUser(@AuthenticationPrincipal UserPrincipal me, @PathVariable Long id) {
        adminService.deleteUser(me, id);
        return Map.of("message", "用户已删除");
    }

    @GetMapping("/groups")
    public List<AdminDtos.GroupView> groups() { return adminService.listGroups(); }

    @GetMapping("/groups/{id}")
    public AdminDtos.GroupDetail group(@PathVariable Long id) { return adminService.groupDetail(id); }

    @PostMapping("/groups")
    @ResponseStatus(HttpStatus.CREATED)
    public AdminDtos.GroupDetail createGroup(@Valid @RequestBody AdminDtos.GroupCreateRequest req) { return adminService.createGroup(req); }

    @PutMapping("/groups/{id}")
    public AdminDtos.GroupDetail updateGroup(@PathVariable Long id, @Valid @RequestBody AdminDtos.GroupUpdateRequest req) { return adminService.updateGroup(id, req); }

    @DeleteMapping("/groups/{id}")
    public Map<String, String> deleteGroup(@PathVariable Long id) {
        adminService.deleteGroup(id);
        return Map.of("message", "群组已删除");
    }

    @GetMapping("/qrcodes")
    public List<QrDtos.QrResponse> qrcodes() { return adminService.listQrCodes(); }

    @GetMapping("/qrcodes/{id}")
    public QrDtos.QrResponse qrcode(@PathVariable Long id) { return adminService.getQrCode(id); }

    @PostMapping("/qrcodes")
    @ResponseStatus(HttpStatus.CREATED)
    public QrDtos.QrResponse createQrcode(@Valid @RequestBody QrDtos.CreateQrRequest req) { return adminService.createQrCode(req); }

    @PutMapping("/qrcodes/{id}")
    public QrDtos.QrResponse updateQrcode(@PathVariable Long id, @Valid @RequestBody QrDtos.UpdateQrRequest req) { return adminService.updateQrCode(id, req); }

    @DeleteMapping("/qrcodes/{id}")
    public Map<String, String> deleteQrcode(@PathVariable Long id) {
        adminService.deleteQrCode(id);
        return Map.of("message", "二维码已删除");
    }

    @GetMapping("/scans")
    public List<AdminDtos.ScanView> scans() { return adminService.listScans(); }

    @GetMapping("/sessions")
    public List<AdminDtos.SessionView> sessions() { return adminService.listSessions(); }

    @DeleteMapping("/sessions/{id}")
    public Map<String, String> revokeSession(@PathVariable Long id) {
        adminService.revokeSession(id);
        return Map.of("message", "会话已下线");
    }
}
