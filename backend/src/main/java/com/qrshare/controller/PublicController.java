package com.qrshare.controller;
import com.qrshare.dto.PublicDtos;
import com.qrshare.security.UserPrincipal;
import com.qrshare.service.QrCodeService;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.http.CacheControl;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;
import java.util.concurrent.TimeUnit;
@RestController @RequestMapping("/api/public")
public class PublicController {
    private final QrCodeService qrCodeService;
    public PublicController(QrCodeService qrCodeService) { this.qrCodeService = qrCodeService; }
    private UserPrincipal principal(Authentication auth) {
        if (auth != null && auth.getPrincipal() instanceof UserPrincipal p) return p;
        return null;
    }
    @GetMapping("/share/{token}")
    public PublicDtos.PublicShareResponse share(@PathVariable String token, Authentication auth) { return qrCodeService.publicShare(token, principal(auth)); }
    @PostMapping("/share/{token}/scan")
    public PublicDtos.ScanResponse scan(@PathVariable String token, HttpServletRequest request) {
        String forwarded = request.getHeader("X-Forwarded-For");
        String ip = (forwarded != null && !forwarded.isBlank()) ? forwarded.split(",")[0].trim() : request.getRemoteAddr();
        long count = qrCodeService.recordScan(token, ip, request.getHeader("User-Agent"));
        return new PublicDtos.ScanResponse(count);
    }
    @GetMapping(value = "/qr/{token}/image", produces = MediaType.IMAGE_PNG_VALUE)
    public ResponseEntity<byte[]> image(@PathVariable String token) {
        byte[] png = qrCodeService.qrPng(token, 720);
        return ResponseEntity.ok().contentType(MediaType.IMAGE_PNG).cacheControl(CacheControl.maxAge(10, TimeUnit.MINUTES)).body(png);
    }
}
