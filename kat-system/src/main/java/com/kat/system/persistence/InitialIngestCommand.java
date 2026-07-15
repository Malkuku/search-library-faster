package com.kat.system.persistence;

import java.util.UUID;

public record InitialIngestCommand(
        UUID documentId,
        UUID versionId,
        UUID sourceAssetId,
        UUID jobId,
        String title,
        String storageKey,
        String sourceContentHash,
        String originalFilename,
        long byteSize,
        String processingConfig,
        String processingConfigHash,
        String versionFingerprint
) {
}
