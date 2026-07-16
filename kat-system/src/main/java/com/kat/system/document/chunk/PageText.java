package com.kat.system.document.chunk;

import java.util.Objects;

public record PageText(int pageNumber, String text) {

    public PageText {
        if (pageNumber < 1) {
            throw new IllegalArgumentException("pageNumber must be positive");
        }
        Objects.requireNonNull(text, "text must not be null");
    }

    public SourceBlock toSourceBlock() {
        return SourceBlock.page(pageNumber, text);
    }
}
