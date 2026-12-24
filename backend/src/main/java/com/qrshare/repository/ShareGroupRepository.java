package com.qrshare.repository;
import com.qrshare.entity.ShareGroup;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.Optional;
public interface ShareGroupRepository extends JpaRepository<ShareGroup, Long> {
    Optional<ShareGroup> findByInviteCode(String inviteCode);
    boolean existsByInviteCode(String inviteCode);
}
