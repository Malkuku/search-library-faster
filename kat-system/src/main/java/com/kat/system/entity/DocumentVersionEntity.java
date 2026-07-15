package com.kat.system.entity;

import lombok.Data;

import java.time.OffsetDateTime;
import java.util.UUID;

@Data
public class DocumentVersionEntity {
    private UUID documentVersionId;
    private UUID documentId;
    private String status;
    private String processingConfig;
    private String processingConfigHash;
    private String versionFingerprint;
    private OffsetDateTime createdAt;
    private OffsetDateTime updatedAt;
}
