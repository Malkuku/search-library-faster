package com.kat.system.ingest;

public class JobExecutionFailure extends RuntimeException {

    private final String stage;
    private final IngestErrorCode errorCode;

    public JobExecutionFailure(String stage, IngestErrorCode errorCode, String message, Throwable cause) {
        super(message, cause);
        this.stage = stage;
        this.errorCode = errorCode;
    }

    public String stage() {
        return stage;
    }

    public IngestErrorCode errorCode() {
        return errorCode;
    }
}
