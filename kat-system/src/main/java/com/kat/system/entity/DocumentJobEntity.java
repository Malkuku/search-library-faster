package com.kat.system.entity;

import lombok.Data;

import java.time.OffsetDateTime;

@Data
public class DocumentJobEntity {
    private String documentJobId;
    private String documentId;
    private String documentVersionId;
    private String jobType;
    private String status;
    private String stage;
    private Boolean retryable;
    private String errorCode;
    private String errorMessage;
    private Integer attemptNumber;
    private String lockedBy;
    private OffsetDateTime leaseExpiresAt;
    private OffsetDateTime heartbeatAt;
    private OffsetDateTime startedAt;
    private OffsetDateTime finishedAt;
    private OffsetDateTime createdAt;
    private OffsetDateTime updatedAt;
}
