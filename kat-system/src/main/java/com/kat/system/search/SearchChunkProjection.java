package com.kat.system.search;

import com.kat.system.document.chunk.ContentChunkDraft;

import java.util.List;
import java.util.Map;
import java.util.UUID;

public record SearchChunkProjection(
        UUID contentChunkId,
        UUID documentId,
        UUID documentVersionId,
        String title,
        List<String> tags,
        String sourceType,
        String content,
        int ordinal,
        int pageNumber,
        boolean published
) {
    public static SearchChunkProjection from(UUID documentId, String title, String sourceType,
                                             ContentChunkDraft chunk) {
        return new SearchChunkProjection(
                chunk.contentChunkId(), documentId, chunk.documentVersionId(), title,
                List.of(), sourceType, chunk.content(), chunk.ordinal(), chunk.pageNumber(), false
        );
    }

    public Map<String, Object> document() {
        return Map.ofEntries(
                Map.entry("contentChunkId", contentChunkId.toString()),
                Map.entry("documentId", documentId.toString()),
                Map.entry("documentVersionId", documentVersionId.toString()),
                Map.entry("title", title),
                Map.entry("tags", tags),
                Map.entry("sourceType", sourceType),
                Map.entry("content", content),
                Map.entry("ordinal", ordinal),
                Map.entry("pageNumber", pageNumber),
                Map.entry("isPublished", published)
        );
    }
}
