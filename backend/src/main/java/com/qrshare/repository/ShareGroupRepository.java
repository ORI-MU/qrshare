package com.qrshare.repository;
import com.qrshare.entity.ShareGroup;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import java.util.List;
import java.util.Optional;
public interface ShareGroupRepository extends JpaRepository<ShareGroup, Long> {
    Optional<ShareGroup> findByInviteCode(String inviteCode);
    boolean existsByInviteCode(String inviteCode);
    /** Delete the group row; DB foreign keys cascade members, QR codes and scan records atomically. */
    @Modifying(clearAutomatically = true, flushAutomatically = true)
    @Query(value = "delete from share_groups where id = :id", nativeQuery = true)
    int deleteGroupCascade(@Param("id") Long id);
    List<ShareGroup> findAllByOrderByCreatedAtDesc();
    List<ShareGroup> findAllByOwnerId(Long ownerId);
    long countByOwnerId(Long ownerId);
}
