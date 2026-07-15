package com.kat.system.ingest;

public class IngestException extends RuntimeException {

    private final IngestErrorCode errorCode;

    public IngestException(IngestErrorCode errorCode, String message) {
        super(message);
        this.errorCode = errorCode;
    }

    public IngestException(IngestErrorCode errorCode, String message, Throwable cause) {
        super(message, cause);
        this.errorCode = errorCode;
    }

    public IngestErrorCode errorCode() {
        return errorCode;
    }
}
