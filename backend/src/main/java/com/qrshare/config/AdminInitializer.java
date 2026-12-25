package com.qrshare.config;

import com.qrshare.entity.User;
import com.qrshare.repository.UserRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

/** 启动时确保管理员账号存在（默认 ori / 114514，可用 ADMIN_USERNAME / ADMIN_PASSWORD 覆盖）。 */
@Slf4j
@Component
@RequiredArgsConstructor
public class AdminInitializer implements ApplicationRunner {
    private final UserRepository userRepo;
    private final PasswordEncoder passwordEncoder;

    @Value("${app.admin.username:ori}")
    private String adminUsername;
    @Value("${app.admin.password:114514}")
    private String adminPassword;
    @Value("${app.admin.display-name:ORI}")
    private String adminDisplayName;

    @Override
    @Transactional
    public void run(ApplicationArguments args) {
        String username = adminUsername == null ? "ori" : adminUsername.trim().toLowerCase();
        if (username.isEmpty() || adminPassword == null || adminPassword.isBlank()) {
            log.warn("管理员初始化跳过：ADMIN_USERNAME 或 ADMIN_PASSWORD 为空");
            return;
        }
        User admin = userRepo.findByUsername(username).orElse(null);
        if (admin == null) {
            admin = new User();
            admin.setUsername(username);
            admin.setDisplayName(adminDisplayName == null || adminDisplayName.isBlank() ? "ORI" : adminDisplayName.trim());
            admin.setEmail(null);
            admin.setRole("ADMIN");
            admin.setPasswordHash(passwordEncoder.encode(adminPassword));
            userRepo.save(admin);
            log.info("已创建管理员账号 {}", username);
        } else {
            boolean changed = false;
            if (!"ADMIN".equals(admin.getRole())) { admin.setRole("ADMIN"); changed = true; }
            if (admin.getPasswordHash() == null || !passwordEncoder.matches(adminPassword, admin.getPasswordHash())) {
                admin.setPasswordHash(passwordEncoder.encode(adminPassword));
                changed = true;
            }
            if (changed) {
                userRepo.save(admin);
                log.info("已将账号 {} 更新为管理员并同步初始密码", username);
            }
        }
    }
}
