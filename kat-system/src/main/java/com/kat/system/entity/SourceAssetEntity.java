package com.kat.system.entity;

import lombok.Data;

import java.time.OffsetDateTime;
import java.util.UUID;

@Data
public class SourceAssetEntity {
    private UUID sourceAssetId;
    private UUID documentVersionId;
    private String sourceType;
    private String mediaType;
    private String storageKey;
    private String sourceContentHash;
    private String extractedText;
    private String originalFileName;
    private Long byteSize;
    private OffsetDateTime createdAt;
    private OffsetDateTime updatedAt;
}
