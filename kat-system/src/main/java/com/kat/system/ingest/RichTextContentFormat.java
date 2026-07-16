package com.kat.system.ingest;

import java.util.Locale;

public enum RichTextContentFormat {
    HTML("text/html"),
    MARKDOWN("text/markdown");

    private final String mediaType;

    RichTextContentFormat(String mediaType) {
        this.mediaType = mediaType;
    }

    public String mediaType() {
        return mediaType;
    }

    public static RichTextContentFormat parse(String value) {
        if (value == null || value.isBlank()) {
            return null;
        }
        try {
            return valueOf(value.strip().toUpperCase(Locale.ROOT));
        } catch (IllegalArgumentException exception) {
            return null;
        }
    }
}
