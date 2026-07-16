package com.kat.system.document.chunk;

import java.util.Objects;
import java.util.List;
import java.util.UUID;

public record ContentChunkDraft(
        UUID contentChunkId,
        UUID documentVersionId,
        String content,
        int ordinal,
        int startOffset,
        int endOffset,
        Integer pageNumber,
        String anchorId,
        List<String> structurePath
) {

    public ContentChunkDraft {
        Objects.requireNonNull(contentChunkId, "contentChunkId must not be null");
        Objects.requireNonNull(documentVersionId, "documentVersionId must not be null");
        Objects.requireNonNull(content, "content must not be null");
        if (content.isBlank()) {
            throw new IllegalArgumentException("content must not be blank");
        }
        if (ordinal < 0) {
            throw new IllegalArgumentException("ordinal must not be negative");
        }
        if (startOffset < 0 || endOffset <= startOffset) {
            throw new IllegalArgumentException("offsets must define a non-empty range");
        }
        if (pageNumber != null && pageNumber < 1) {
            throw new IllegalArgumentException("pageNumber must be positive");
        }
        if (anchorId != null && anchorId.isBlank()) {
            anchorId = null;
        }
        structurePath = List.copyOf(Objects.requireNonNullElse(structurePath, List.of()));
    }

    public ContentChunkDraft(UUID contentChunkId, UUID documentVersionId, String content, int ordinal,
                             int startOffset, int endOffset, int pageNumber) {
        this(contentChunkId, documentVersionId, content, ordinal, startOffset, endOffset,
                pageNumber, null, List.of());
    }
}
