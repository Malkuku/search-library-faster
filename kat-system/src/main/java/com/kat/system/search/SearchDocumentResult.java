package com.kat.system.search;

import java.util.List;
import java.util.UUID;

public record SearchDocumentResult(
        UUID documentId,
        String title,
        String sourceType,
        double score,
        List<SearchChunkResult> chunks
) {
}
