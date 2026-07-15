package com.kat.system.ingest;

import com.kat.system.entity.DocumentJobEntity;

import java.time.OffsetDateTime;
import java.util.UUID;

public record JobStatusResponse(
        UUID jobId,
        UUID documentId,
        UUID versionId,
        String status,
        String stage,
        boolean retryable,
        String errorCode,
        String errorMessage,
        OffsetDateTime startedAt,
        OffsetDateTime finishedAt
) {
    public static JobStatusResponse from(DocumentJobEntity job) {
        return new JobStatusResponse(
                UUID.fromString(job.getDocumentJobId()),
                UUID.fromString(job.getDocumentId()),
                UUID.fromString(job.getDocumentVersionId()),
                job.getStatus(), job.getStage(), Boolean.TRUE.equals(job.getRetryable()),
                job.getErrorCode(), job.getErrorMessage(), job.getStartedAt(), job.getFinishedAt()
        );
    }
}
