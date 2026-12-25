package com.qrshare.repository;
import com.qrshare.entity.User;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import java.util.Optional;
public interface UserRepository extends JpaRepository<User, Long> {
    Optional<User> findByUsername(String username);
    boolean existsByUsername(String username);
    long countByRole(String role);
    /** Delete a user after their owned groups and created QR codes have been cleaned up. */
    @Modifying(clearAutomatically = true, flushAutomatically = true)
    @Query(value = "delete from app_users where id = :id", nativeQuery = true)
    int deleteUserCascade(@Param("id") Long id);
}
