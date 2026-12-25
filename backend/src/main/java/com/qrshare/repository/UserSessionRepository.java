package com.qrshare.repository;
import com.qrshare.entity.UserSession;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import java.util.Optional;
import java.util.List;
import java.time.Instant;
public interface UserSessionRepository extends JpaRepository<UserSession, Long> {
    @EntityGraph(attributePaths = "user")
    Optional<UserSession> findByTokenHash(String tokenHash);
    void deleteByTokenHash(String tokenHash);
    @EntityGraph(attributePaths = "user")
    List<UserSession> findAllByOrderByCreatedAtDesc();
    long countByExpiresAtAfter(Instant now);
    long countByUserId(Long userId);
    @Modifying(clearAutomatically = true, flushAutomatically = true)
    @Query(value = "delete from user_sessions where user_id = :userId", nativeQuery = true)
    int deleteSessionsByUserId(@Param("userId") Long userId);
}
