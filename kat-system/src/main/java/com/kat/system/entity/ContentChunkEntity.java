package com.kat.system.entity;

import lombok.Data;

import java.time.OffsetDateTime;

@Data
public class ContentChunkEntity {
    private String contentChunkId;
    private String documentId;
    private String documentVersionId;
    private String content;
    private Integer ordinal;
    private Integer startOffset;
    private Integer endOffset;
    private Integer pageNumber;
    private String anchorId;
    private String[] structurePath;
    private OffsetDateTime createdAt;
}
