package com.kat.system.entity;

import lombok.Data;

import java.time.OffsetDateTime;
import java.util.UUID;

@Data
public class DocumentEntity {
    private UUID documentId;
    private UUID currentVersionId;
    private String title;
    private OffsetDateTime deletedAt;
    private OffsetDateTime createdAt;
    private OffsetDateTime updatedAt;
}
