package com.qrshare.repository;
import com.qrshare.entity.QrCode;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
public interface QrCodeRepository extends JpaRepository<QrCode, Long> {
    @EntityGraph(attributePaths = {"group", "creator"})
    List<QrCode> findAllByGroupIdInOrderByUpdatedAtDesc(Collection<Long> groupIds);
    @EntityGraph(attributePaths = {"group", "creator"})
    Optional<QrCode> findByShareToken(String shareToken);
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select q from QrCode q where q.shareToken = :token")
    Optional<QrCode> findByShareTokenForUpdate(@Param("token") String token);
    boolean existsByShareToken(String shareToken);
    long countByGroupId(Long groupId);
    /** Lightweight projection used before deleting a group so uploaded image files can be cleaned up. */
    @Query(value = "select distinct content from qr_codes where group_id = :groupId and type = 'IMAGE' and content is not null", nativeQuery = true)
    List<String> findImageContentsByGroupId(@Param("groupId") Long groupId);
    @Query("select q.group.id, count(q) from QrCode q where q.group.id in :groupIds group by q.group.id")
    List<Object[]> countGroupedByGroupIds(@Param("groupIds") Collection<Long> groupIds);
    @EntityGraph(attributePaths = {"group", "creator"})
    List<QrCode> findAllByOrderByUpdatedAtDesc();
    @EntityGraph(attributePaths = {"group", "creator"})
    List<QrCode> findAllByCreatorId(Long creatorId);
    long countByCreatorId(Long creatorId);
    @Modifying(clearAutomatically = true, flushAutomatically = true)
    @Query(value = "delete from qr_codes where id = :id", nativeQuery = true)
    int deleteQrCascade(@Param("id") Long id);
}
