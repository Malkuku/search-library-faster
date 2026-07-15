package com.kat.system.entity;

import lombok.Data;

import java.time.OffsetDateTime;
import java.util.UUID;

@Data
public class ContentChunkEntity {
    private UUID contentChunkId;
    private UUID documentId;
    private UUID documentVersionId;
    private String content;
    private Integer ordinal;
    private Integer startOffset;
    private Integer endOffset;
    private Integer pageNumber;
    private OffsetDateTime createdAt;
}
