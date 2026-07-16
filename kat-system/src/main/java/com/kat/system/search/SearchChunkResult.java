package com.kat.system.search;

import java.util.List;
import java.util.UUID;

public record SearchChunkResult(
        UUID contentChunkId,
        UUID documentVersionId,
        double chunkScore,
        String snippet,
        List<String> highlights,
        Integer pageNumber,
        String anchorId,
        List<String> structurePath,
        int ordinal
) {
}
