package com.kat.system.persistence;

import java.util.UUID;

public record InitialIngestCommand(
        UUID documentId,
        UUID versionId,
        UUID sourceAssetId,
        UUID jobId,
        String title,
        String sourceType,
        String mediaType,
        String storageKey,
        String sourceContent,
        String sourceContentHash,
        String originalFilename,
        Long byteSize,
        String processingConfig,
        String processingConfigHash,
        String versionFingerprint
) {
}
