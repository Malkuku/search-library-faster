package com.kat.system.entity;

import lombok.Data;

import java.time.OffsetDateTime;

@Data
public class SourceAssetEntity {
    private String sourceAssetId;
    private String documentVersionId;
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
