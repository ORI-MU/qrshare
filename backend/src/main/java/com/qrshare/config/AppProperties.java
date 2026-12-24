package com.qrshare.config;
import lombok.Getter;
import lombok.Setter;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.stereotype.Component;
@Getter @Setter @Component
@ConfigurationProperties(prefix = "app")
public class AppProperties {
    private String baseUrl = "http://localhost:5173";
    private String uploadDir = "./uploads";
    private String corsOrigins = "http://localhost:5173";
    private long tokenTtlHours = 168;
    private long storageQuotaBytes = 8L * 1024 * 1024 * 1024;
    private long maxImageBytes = 5L * 1024 * 1024;
    /** 图片存储方式：local（默认，本地 uploads 目录）或 supabase（Supabase Storage 公共 bucket） */
    private String storageProvider = "local";
    private String supabaseUrl = "";
    private String supabaseServiceRoleKey = "";
    private String supabaseStorageBucket = "qr-images";
}
