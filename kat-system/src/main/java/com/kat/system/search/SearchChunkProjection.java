package com.kat.system.search;

import com.kat.system.document.chunk.ContentChunkDraft;

import java.util.List;
import java.util.LinkedHashMap;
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
        Integer pageNumber,
        String anchorId,
        List<String> structurePath,
        boolean published
) {
    public static SearchChunkProjection from(UUID documentId, String title, String sourceType,
                                             ContentChunkDraft chunk) {
        return new SearchChunkProjection(
                chunk.contentChunkId(), documentId, chunk.documentVersionId(), title,
                List.of(), sourceType, chunk.content(), chunk.ordinal(), chunk.pageNumber(),
                chunk.anchorId(), chunk.structurePath(), false
        );
    }

    public Map<String, Object> document() {
        Map<String, Object> document = new LinkedHashMap<>();
        document.put("contentChunkId", contentChunkId.toString());
        document.put("documentId", documentId.toString());
        document.put("documentVersionId", documentVersionId.toString());
        document.put("title", title);
        document.put("tags", tags);
        document.put("sourceType", sourceType);
        document.put("content", content);
        document.put("ordinal", ordinal);
        if (pageNumber != null) {
            document.put("pageNumber", pageNumber);
        }
        if (anchorId != null) {
            document.put("anchorId", anchorId);
        }
        document.put("structurePath", structurePath);
        document.put("isPublished", published);
        return document;
    }
}
