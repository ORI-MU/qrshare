package com.qrshare.controller;
import com.qrshare.dto.DashboardStatsResponse;
import com.qrshare.dto.QrDtos;
import com.qrshare.security.UserPrincipal;
import com.qrshare.service.QrCodeService;
import jakarta.validation.Valid;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;
import java.util.Map;
@RestController @RequestMapping("/api")
public class QrCodeController {
    private final QrCodeService qrCodeService;
    public QrCodeController(QrCodeService qrCodeService) { this.qrCodeService = qrCodeService; }
    @GetMapping("/qrcodes")
    public QrDtos.PageResult<QrDtos.QrResponse> list(@AuthenticationPrincipal UserPrincipal me,
            @RequestParam(required = false) Long groupId, @RequestParam(required = false) String type,
            @RequestParam(required = false) String keyword, @RequestParam(defaultValue = "recent") String sort,
            @RequestParam(defaultValue = "0") int page, @RequestParam(defaultValue = "12") int size) {
        return qrCodeService.list(me, groupId, type, keyword, sort, page, size);
    }
    @GetMapping("/qrcodes/{id}") public QrDtos.QrResponse get(@AuthenticationPrincipal UserPrincipal me, @PathVariable Long id) { return qrCodeService.get(me, id); }
    @PostMapping("/qrcodes") public QrDtos.QrResponse create(@AuthenticationPrincipal UserPrincipal me, @Valid @RequestBody QrDtos.CreateQrRequest req) { return qrCodeService.create(me, req); }
    @PutMapping("/qrcodes/{id}") public QrDtos.QrResponse update(@AuthenticationPrincipal UserPrincipal me, @PathVariable Long id, @Valid @RequestBody QrDtos.UpdateQrRequest req) { return qrCodeService.update(me, id, req); }
    @DeleteMapping("/qrcodes/{id}") public Map<String, String> delete(@AuthenticationPrincipal UserPrincipal me, @PathVariable Long id) { qrCodeService.delete(me, id); return Map.of("message", "二维码已删除"); }
    @GetMapping("/stats") public DashboardStatsResponse stats(@AuthenticationPrincipal UserPrincipal me, @RequestParam(required = false) Long groupId) { return qrCodeService.stats(me, groupId); }
}
