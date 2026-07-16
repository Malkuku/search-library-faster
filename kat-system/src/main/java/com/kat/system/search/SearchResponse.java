package com.kat.system.search;

import java.util.List;

public record SearchResponse(
        String query,
        int page,
        int pageSize,
        int totalDocuments,
        List<SearchDocumentResult> documents
) {
}
