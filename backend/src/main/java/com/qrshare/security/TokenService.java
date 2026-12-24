package com.qrshare.security;
import com.qrshare.config.AppProperties;
import com.qrshare.entity.User;
import com.qrshare.entity.UserSession;
import com.qrshare.repository.UserSessionRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.SecureRandom;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.Base64;
import java.util.HexFormat;
import java.util.Optional;
@Service
public class TokenService {
    private final UserSessionRepository sessions;
    private final AppProperties props;
    private final SecureRandom random = new SecureRandom();
    public TokenService(UserSessionRepository sessions, AppProperties props) { this.sessions = sessions; this.props = props; }
    public static String sha256(String text) {
        try {
            MessageDigest md = MessageDigest.getInstance("SHA-256");
            return HexFormat.of().formatHex(md.digest(text.getBytes(StandardCharsets.UTF_8)));
        } catch (Exception e) { throw new IllegalStateException(e); }
    }
    @Transactional
    public String create(User user) {
        byte[] bytes = new byte[36];
        random.nextBytes(bytes);
        String token = Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
        UserSession s = new UserSession();
        s.setTokenHash(sha256(token));
        s.setUser(user);
        s.setCreatedAt(Instant.now());
        s.setExpiresAt(Instant.now().plus(props.getTokenTtlHours(), ChronoUnit.HOURS));
        sessions.save(s);
        return token;
    }
    @Transactional(readOnly = true)
    public Optional<User> resolve(String token) {
        if (token == null || token.isBlank()) return Optional.empty();
        return sessions.findByTokenHash(sha256(token)).filter(s -> s.getExpiresAt().isAfter(Instant.now())).map(UserSession::getUser);
    }
    @Transactional public void revoke(String token) { if (token != null && !token.isBlank()) sessions.deleteByTokenHash(sha256(token)); }
}
