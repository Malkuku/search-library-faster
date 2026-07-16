package com.kat.system.storage;

import com.kat.system.ingest.IngestErrorCode;

import java.util.Locale;

public enum SourceFileKind {
    PDF("PDF", ".pdf", "application/pdf", "source.pdf", IngestErrorCode.INVALID_PDF, true),
    DOCX("DOCX", ".docx",
            "application/vnd.openxmlformats-officedocument.wordprocessingml.document",
            "source.docx", IngestErrorCode.INVALID_DOCX, false);

    private final String sourceType;
    private final String extension;
    private final String mediaType;
    private final String storedName;
    private final IngestErrorCode invalidErrorCode;
    private final boolean validatePdfSignature;

    SourceFileKind(String sourceType, String extension, String mediaType, String storedName,
                   IngestErrorCode invalidErrorCode, boolean validatePdfSignature) {
        this.sourceType = sourceType;
        this.extension = extension;
        this.mediaType = mediaType;
        this.storedName = storedName;
        this.invalidErrorCode = invalidErrorCode;
        this.validatePdfSignature = validatePdfSignature;
    }

    public String sourceType() {
        return sourceType;
    }

    public String extension() {
        return extension;
    }

    public String mediaType() {
        return mediaType;
    }

    public String storedName() {
        return storedName;
    }

    public IngestErrorCode invalidErrorCode() {
        return invalidErrorCode;
    }

    public boolean validatePdfSignature() {
        return validatePdfSignature;
    }

    public static SourceFileKind from(String filename, String contentType) {
        if (filename == null || contentType == null) {
            return null;
        }
        String lowerName = filename.toLowerCase(Locale.ROOT);
        for (SourceFileKind kind : values()) {
            if (lowerName.endsWith(kind.extension()) && kind.mediaType().equalsIgnoreCase(contentType)) {
                return kind;
            }
        }
        return null;
    }
}
