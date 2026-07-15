package com.kat.system.ingest;

public enum IngestErrorCode {
    INVALID_PDF("INVALID_PDF", false),
    FILE_TOO_LARGE("FILE_TOO_LARGE", false),
    STORAGE_PATH_INVALID("STORAGE_PATH_INVALID", false),
    STORAGE_WRITE_FAILED("STORAGE_WRITE_FAILED", true),
    STORAGE_READ_FAILED("STORAGE_READ_FAILED", true),
    PDF_PARSE_FAILED("PDF_PARSE_FAILED", false),
    PDF_NO_TEXT("PDF_NO_TEXT", false),
    DATABASE_WRITE_FAILED("DATABASE_WRITE_FAILED", true),
    OPENSEARCH_FAILED("OPENSEARCH_FAILED", true),
    INDEX_COUNT_MISMATCH("INDEX_COUNT_MISMATCH", true),
    DOCUMENT_DELETED("DOCUMENT_DELETED", false),
    JOB_STATE_CONFLICT("JOB_STATE_CONFLICT", true),
    UNEXPECTED_ERROR("UNEXPECTED_ERROR", true);

    private final String code;
    private final boolean retryable;

    IngestErrorCode(String code, boolean retryable) {
        this.code = code;
        this.retryable = retryable;
    }

    public String code() {
        return code;
    }

    public boolean retryable() {
        return retryable;
    }
}
