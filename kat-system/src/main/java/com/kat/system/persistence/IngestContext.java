package com.kat.system.persistence;

import lombok.Data;

import java.time.OffsetDateTime;
import java.util.UUID;

@Data
public class IngestContext {
    private UUID documentId;
    private UUID documentVersionId;
    private String title;
    private OffsetDateTime deletedAt;
    private String storageKey;
    private String sourceType;
}
