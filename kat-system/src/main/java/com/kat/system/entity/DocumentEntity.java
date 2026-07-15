package com.kat.system.entity;

import lombok.Data;

import java.time.OffsetDateTime;

@Data
public class DocumentEntity {
    private String documentId;
    private String currentVersionId;
    private String title;
    private OffsetDateTime deletedAt;
    private OffsetDateTime createdAt;
    private OffsetDateTime updatedAt;
}
