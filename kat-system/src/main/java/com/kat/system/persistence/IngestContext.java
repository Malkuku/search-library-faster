package com.kat.system.persistence;

import lombok.Data;

import java.time.OffsetDateTime;

@Data
public class IngestContext {
    private String documentId;
    private String documentVersionId;
    private String title;
    private OffsetDateTime deletedAt;
    private String storageKey;
    private String sourceType;
}
