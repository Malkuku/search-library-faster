package com.kat.system.search;

import java.util.List;
import java.util.UUID;

public record SearchIndexHit(
        UUID contentChunkId,
        UUID documentId,
        UUID documentVersionId,
        double score,
        String content,
        String snippet,
        List<String> highlights,
        Integer pageNumber,
        String anchorId,
        List<String> structurePath,
        int ordinal
) {
}
