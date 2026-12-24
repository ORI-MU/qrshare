package com.qrshare.dto;
import java.util.Map;
public record DashboardStatsResponse(long activeGroups, long totalQrCodes, long totalScans, long scansToday, long storageUsedBytes, long storageQuotaBytes, Map<String, Long> typeCounts) {}
