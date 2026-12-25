package com.qrshare.repository;
import com.qrshare.entity.ScanRecord;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import java.time.Instant;
import java.util.Collection;
import java.util.List;
public interface ScanRecordRepository extends JpaRepository<ScanRecord, Long> {
    @Query("select count(s) from ScanRecord s where s.qrCode.group.id in :groupIds and s.scannedAt >= :since")
    long countInGroupsSince(@Param("groupIds") Collection<Long> groupIds, @Param("since") Instant since);
    @Query("select s from ScanRecord s join fetch s.qrCode q join fetch q.group order by s.scannedAt desc")
    List<ScanRecord> findAllWithDetails();
}
