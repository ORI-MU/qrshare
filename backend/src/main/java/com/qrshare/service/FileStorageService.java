package com.qrshare.service;

import com.qrshare.config.AppProperties;
import com.qrshare.dto.PublicDtos;
import com.qrshare.exception.ApiException;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.io.InputStream;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.nio.file.StandardCopyOption;
import java.time.Duration;
import java.util.Map;
import java.util.UUID;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Stream;

/**
 * 二维码图片存储服务。
 * 默认使用本地 uploads 目录；当 STORAGE_PROVIDER=supabase 时上传到 Supabase Storage 公共 bucket，
 * 因此本地开发与云端部署共用同一套业务代码，只通过环境变量切换存储位置。
 */
@Service
public class FileStorageService {
    private static final Map<String, String> ALLOWED = Map.of(
            "image/png", ".png", "image/jpeg", ".jpg", "image/gif", ".gif", "image/webp", ".webp");
    private final Path root;
    private final AppProperties props;
    private final boolean supabaseMode;
    private final String supabaseUrl;
    private final String bucket;
    private final String serviceKey;
    private final HttpClient httpClient;

    public FileStorageService(AppProperties props) {
        this.props = props;
        String provider = props.getStorageProvider() == null ? "local" : props.getStorageProvider().trim();
        this.supabaseMode = "supabase".equalsIgnoreCase(provider);
        this.supabaseUrl = props.getSupabaseUrl() == null ? "" : props.getSupabaseUrl().trim().replaceAll("/+$", "");
        this.bucket = props.getSupabaseStorageBucket() == null || props.getSupabaseStorageBucket().isBlank()
                ? "qr-images" : props.getSupabaseStorageBucket().trim();
        this.serviceKey = props.getSupabaseServiceRoleKey() == null ? "" : props.getSupabaseServiceRoleKey().trim();
        this.httpClient = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(15)).build();
        if (supabaseMode) {
            if (supabaseUrl.isBlank() || serviceKey.isBlank()) {
                throw new IllegalStateException("STORAGE_PROVIDER=supabase 时必须配置 SUPABASE_URL 与 SUPABASE_SERVICE_ROLE_KEY");
            }
            this.root = null;
        } else {
            this.root = Paths.get(props.getUploadDir()).toAbsolutePath().normalize();
            try { Files.createDirectories(root); } catch (IOException e) { throw new IllegalStateException("无法创建上传目录: " + root, e); }
        }
    }

    public PublicDtos.FileUploadResponse storeImage(MultipartFile file) {
        if (file == null || file.isEmpty()) throw new ApiException(HttpStatus.BAD_REQUEST, "请选择要上传的图片");
        if (file.getSize() > props.getMaxImageBytes()) throw new ApiException(HttpStatus.BAD_REQUEST, "图片大小不能超过 5MB");
        String ct = file.getContentType() == null ? "" : file.getContentType().toLowerCase();
        String ext = ALLOWED.get(ct);
        if (ext == null) throw new ApiException(HttpStatus.BAD_REQUEST, "仅支持 PNG、JPG、GIF、WebP 图片");
        if (!hasImageSignature(file, ext)) throw new ApiException(HttpStatus.BAD_REQUEST, "文件内容不是有效的图片");
        String filename = UUID.randomUUID().toString().replace("-", "") + ext;
        if (supabaseMode) {
            return storeImageToSupabase(file, filename, ct);
        }
        try {
            try (InputStream in = file.getInputStream()) { Files.copy(in, root.resolve(filename), StandardCopyOption.REPLACE_EXISTING); }
            return new PublicDtos.FileUploadResponse("/uploads/" + filename, file.getSize());
        } catch (IOException e) { throw new ApiException(HttpStatus.INTERNAL_SERVER_ERROR, "图片保存失败，请稍后再试"); }
    }

    private PublicDtos.FileUploadResponse storeImageToSupabase(MultipartFile file, String filename, String contentType) {
        try {
            byte[] bytes = file.getBytes();
            HttpRequest request = HttpRequest.newBuilder(URI.create(supabaseUrl + "/storage/v1/object/" + bucket + "/" + filename))
                    .timeout(Duration.ofSeconds(30))
                    .header("Authorization", "Bearer " + serviceKey)
                    .header("apikey", serviceKey)
                    .header("Content-Type", contentType)
                    .header("x-upsert", "false")
                    .POST(HttpRequest.BodyPublishers.ofByteArray(bytes))
                    .build();
            HttpResponse<String> response = httpClient.send(request, HttpResponse.BodyHandlers.ofString());
            if (response.statusCode() / 100 != 2) {
                throw new ApiException(HttpStatus.INTERNAL_SERVER_ERROR, "图片上传到云端存储失败，请稍后再试");
            }
            return new PublicDtos.FileUploadResponse(publicUrl(filename), file.getSize());
        } catch (ApiException e) {
            throw e;
        } catch (Exception e) {
            throw new ApiException(HttpStatus.INTERNAL_SERVER_ERROR, "图片上传到云端存储失败，请稍后再试");
        }
    }

    private String publicUrl(String filename) {
        return supabaseUrl + "/storage/v1/object/public/" + bucket + "/" + filename;
    }

    private boolean hasImageSignature(MultipartFile file, String ext) {
        try (InputStream in = file.getInputStream()) {
            byte[] head = in.readNBytes(12);
            if (ext.equals(".png")) return head.length >= 8 && (head[0] & 0xff) == 0x89 && head[1] == 0x50 && head[2] == 0x4E && head[3] == 0x47;
            if (ext.equals(".jpg")) return head.length >= 3 && (head[0] & 0xff) == 0xFF && (head[1] & 0xff) == 0xD8 && (head[2] & 0xff) == 0xFF;
            if (ext.equals(".gif")) return head.length >= 6 && head[0] == 0x47 && head[1] == 0x49 && head[2] == 0x46;
            if (ext.equals(".webp")) return head.length >= 12 && head[0] == 0x52 && head[1] == 0x49 && head[2] == 0x46 && head[3] == 0x46 && head[8] == 0x57 && head[9] == 0x45 && head[10] == 0x42 && head[11] == 0x50;
            return false;
        } catch (IOException e) { return false; }
    }

    public long usedBytes() {
        if (supabaseMode) return supabaseUsedBytes();
        if (!Files.isDirectory(root)) return 0;
        try (Stream<Path> stream = Files.list(root)) {
            return stream.filter(Files::isRegularFile).mapToLong(p -> { try { return Files.size(p); } catch (IOException e) { return 0; } }).sum();
        } catch (IOException e) { return 0; }
    }

    private long supabaseUsedBytes() {
        try {
            String body = "{\"prefix\":\"\",\"limit\":1000,\"offset\":0}";
            HttpRequest request = HttpRequest.newBuilder(URI.create(supabaseUrl + "/storage/v1/object/list/" + bucket))
                    .timeout(Duration.ofSeconds(10))
                    .header("Authorization", "Bearer " + serviceKey)
                    .header("apikey", serviceKey)
                    .header("Content-Type", "application/json")
                    .POST(HttpRequest.BodyPublishers.ofString(body))
                    .build();
            HttpResponse<String> response = httpClient.send(request, HttpResponse.BodyHandlers.ofString());
            if (response.statusCode() / 100 != 2) return 0;
            long total = 0;
            Matcher matcher = Pattern.compile("\\\"size\\\"\\s*:\\s*(\\d+)").matcher(response.body());
            while (matcher.find()) total += Long.parseLong(matcher.group(1));
            return total;
        } catch (Exception e) { return 0; }
    }

    public void deleteByUrl(String url) {
        if (url == null) return;
        if (url.startsWith("/uploads/")) {
            deleteLocal(url.substring("/uploads/".length()));
            return;
        }
        String prefix = supabaseUrl.isBlank() ? "" : supabaseUrl + "/storage/v1/object/public/" + bucket + "/";
        if (!prefix.isEmpty() && url.startsWith(prefix)) {
            deleteSupabase(url.substring(prefix.length()));
        }
    }

    private void deleteLocal(String name) {
        if (root == null || name.isBlank() || name.contains("/") || name.contains("\\") || name.contains("..")) return;
        try { Files.deleteIfExists(root.resolve(name)); } catch (IOException ignored) {}
    }

    private void deleteSupabase(String name) {
        if (serviceKey.isBlank() || name.isBlank() || name.contains("/") || name.contains("\\") || name.contains("..")) return;
        try {
            HttpRequest request = HttpRequest.newBuilder(URI.create(supabaseUrl + "/storage/v1/object/" + bucket + "/" + name))
                    .timeout(Duration.ofSeconds(15))
                    .header("Authorization", "Bearer " + serviceKey)
                    .header("apikey", serviceKey)
                    .DELETE()
                    .build();
            httpClient.send(request, HttpResponse.BodyHandlers.discarding());
        } catch (Exception ignored) {}
    }
}
