package com.kat.system.entity;

import lombok.Data;

import java.time.OffsetDateTime;

@Data
public class DocumentVersionEntity {
    private String documentVersionId;
    private String documentId;
    private String status;
    private String processingConfig;
    private String processingConfigHash;
    private String versionFingerprint;
    private OffsetDateTime createdAt;
    private OffsetDateTime updatedAt;
}
