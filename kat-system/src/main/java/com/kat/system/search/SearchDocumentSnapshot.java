package com.kat.system.search;

import lombok.Data;

import java.time.OffsetDateTime;

@Data
public class SearchDocumentSnapshot {
    private String documentId;
    private String currentVersionId;
    private String title;
    private OffsetDateTime deletedAt;
    private String sourceType;
}
