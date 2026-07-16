package com.kat.system.document.chunk;

import java.util.List;
import java.util.Objects;

public record SourceBlock(
        String text,
        Integer pageNumber,
        String anchorId,
        List<String> structurePath
) {

    public SourceBlock {
        Objects.requireNonNull(text, "text must not be null");
        if (pageNumber != null && pageNumber < 1) {
            throw new IllegalArgumentException("pageNumber must be positive");
        }
        anchorId = normalizeAnchor(anchorId);
        structurePath = List.copyOf(Objects.requireNonNullElse(structurePath, List.of()));
    }

    public static SourceBlock page(int pageNumber, String text) {
        return new SourceBlock(text, pageNumber, null, List.of());
    }

    public static SourceBlock located(String text, String anchorId, List<String> structurePath) {
        return new SourceBlock(text, null, anchorId, structurePath);
    }

    private static String normalizeAnchor(String anchorId) {
        if (anchorId == null || anchorId.isBlank()) {
            return null;
        }
        String stripped = anchorId.strip();
        return stripped.length() <= 500 ? stripped : stripped.substring(0, 500);
    }
}
