package com.kat.system.entity;

import lombok.Data;

import java.time.OffsetDateTime;
import java.util.UUID;

@Data
public class DocumentJobEntity {
    private UUID documentJobId;
    private UUID documentId;
    private UUID documentVersionId;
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
