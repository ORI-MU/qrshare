package com.qrshare.entity;
import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import java.time.Instant;
@Getter @Setter @NoArgsConstructor
@Entity @Table(name = "scan_records")
public class ScanRecord {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY) private Long id;
    @ManyToOne(fetch = FetchType.LAZY, optional = false) @JoinColumn(name = "qr_code_id") private QrCode qrCode;
    @Column(name = "scanned_at", nullable = false) private Instant scannedAt;
    @Column(name = "ip_address", length = 64) private String ipAddress;
    @Column(name = "user_agent", length = 255) private String userAgent;
}
