package com.kat.system.document.chunk;

import java.util.List;
import java.util.Objects;

public record ChunkingResult(String extractedText, List<ContentChunkDraft> chunks) {

    public ChunkingResult {
        Objects.requireNonNull(extractedText, "extractedText must not be null");
        chunks = List.copyOf(Objects.requireNonNull(chunks, "chunks must not be null"));
    }
}
