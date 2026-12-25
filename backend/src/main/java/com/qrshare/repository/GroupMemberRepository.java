package com.qrshare.repository;
import com.qrshare.entity.GroupMember;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import java.util.List;
import java.util.Optional;
public interface GroupMemberRepository extends JpaRepository<GroupMember, Long> {
    Optional<GroupMember> findByGroupIdAndUserId(Long groupId, Long userId);
    boolean existsByGroupIdAndUserId(Long groupId, Long userId);
    long countByGroupId(Long groupId);
    long countByUserId(Long userId);
    @EntityGraph(attributePaths = {"user", "group"})
    List<GroupMember> findAllByUserId(Long userId);
    @EntityGraph(attributePaths = "user")
    List<GroupMember> findAllByGroupIdOrderByJoinedAtAsc(Long groupId);
    @Modifying
    @Query("delete from GroupMember m where m.group.id = :groupId and m.user.id = :userId")
    int deleteMembership(@Param("groupId") Long groupId, @Param("userId") Long userId);
}
