package com.kat.system.persistence;

import com.kat.system.document.chunk.ContentChunkDraft;
import com.kat.system.entity.ContentChunkEntity;
import com.kat.system.entity.DocumentJobEntity;
import com.kat.system.ingest.IngestErrorCode;
import com.kat.system.ingest.IngestException;
import com.kat.system.mapper.ContentChunkMapper;
import com.kat.system.mapper.DocumentJobMapper;
import com.kat.system.mapper.DocumentMapper;
import com.kat.system.mapper.DocumentVersionMapper;
import com.kat.system.mapper.SourceAssetMapper;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.UUID;

@Repository
public class IngestPersistence {

    private final DocumentMapper documentMapper;
    private final DocumentVersionMapper versionMapper;
    private final SourceAssetMapper sourceAssetMapper;
    private final ContentChunkMapper chunkMapper;
    private final DocumentJobMapper jobMapper;

    public IngestPersistence(DocumentMapper documentMapper,
                             DocumentVersionMapper versionMapper,
                             SourceAssetMapper sourceAssetMapper,
                             ContentChunkMapper chunkMapper,
                             DocumentJobMapper jobMapper) {
        this.documentMapper = documentMapper;
        this.versionMapper = versionMapper;
        this.sourceAssetMapper = sourceAssetMapper;
        this.chunkMapper = chunkMapper;
        this.jobMapper = jobMapper;
    }

    @Transactional
    public void createInitial(InitialIngestCommand command) {
        requireOne(documentMapper.insertInitial(command.documentId().toString(), command.title()), "insert document");
        requireOne(versionMapper.insertInitial(
                command.versionId().toString(),
                command.documentId().toString(),
                command.processingConfig(),
                command.processingConfigHash(),
                command.versionFingerprint()
        ), "insert document version");
        requireOne(sourceAssetMapper.insertInitial(
                command.sourceAssetId().toString(),
                command.versionId().toString(),
                command.sourceType(),
                command.mediaType(),
                command.storageKey(),
                command.sourceContent(),
                command.sourceContentHash(),
                command.originalFilename(),
                command.byteSize()
        ), "insert source asset");
        requireOne(jobMapper.insertIngest(
                        command.jobId().toString(), command.documentId().toString(), command.versionId().toString()),
                "insert ingest job");
    }

    @Transactional
    public DocumentJobEntity claimNext(String workerId, long leaseSeconds) {
        return jobMapper.claimNext(workerId, leaseSeconds);
    }

    @Transactional(readOnly = true)
    public IngestContext loadContext(UUID versionId) {
        IngestContext context = sourceAssetMapper.selectIngestContext(versionId.toString());
        if (context == null) {
            throw new IngestException(IngestErrorCode.DATABASE_WRITE_FAILED,
                    "Ingest context not found for version " + versionId);
        }
        return context;
    }

    @Transactional
    public void prepareVersionForProcessing(UUID documentId, UUID versionId) {
        documentMapper.clearCurrentVersion(documentId.toString(), versionId.toString());
        requireOne(versionMapper.markProcessing(versionId.toString()), "mark version PROCESSING");
    }

    @Transactional
    public void updateStage(UUID jobId, String workerId, String stage, long leaseSeconds) {
        requireOne(jobMapper.updateStage(jobId.toString(), workerId, stage, leaseSeconds),
                "update job stage to " + stage);
    }

    @Transactional
    public void persistChunks(UUID documentId, UUID versionId, String extractedText,
                              List<ContentChunkDraft> chunks) {
        if (chunks.isEmpty()) {
            throw new IngestException(IngestErrorCode.PDF_NO_TEXT,
                    "Parsed PDF produced no non-empty chunks");
        }
        requireOne(sourceAssetMapper.updateExtractedText(versionId.toString(), extractedText), "persist extracted text");
        chunkMapper.deleteByVersion(versionId.toString());
        for (ContentChunkDraft draft : chunks) {
            ContentChunkEntity entity = new ContentChunkEntity();
            entity.setContentChunkId(draft.contentChunkId().toString());
            entity.setDocumentId(documentId.toString());
            entity.setDocumentVersionId(versionId.toString());
            entity.setContent(draft.content());
            entity.setOrdinal(draft.ordinal());
            entity.setStartOffset(draft.startOffset());
            entity.setEndOffset(draft.endOffset());
            entity.setPageNumber(draft.pageNumber());
            entity.setAnchorId(draft.anchorId());
            entity.setStructurePath(draft.structurePath().toArray(String[]::new));
            requireOne(chunkMapper.insert(entity), "insert content chunk " + draft.ordinal());
        }
    }

    @Transactional
    public void markReadyAndCurrent(UUID documentId, UUID versionId) {
        requireOne(versionMapper.markReady(versionId.toString()), "mark version READY");
        requireOne(documentMapper.markCurrentVersion(documentId.toString(), versionId.toString()), "switch current version");
    }

    @Transactional
    public void markSucceeded(UUID jobId, String workerId) {
        requireOne(jobMapper.markSucceeded(jobId.toString(), workerId), "mark job SUCCEEDED");
    }

    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public void markFailed(DocumentJobEntity job, String workerId, String failedStage,
                           IngestErrorCode errorCode, String errorMessage) {
        versionMapper.forceFailed(job.getDocumentVersionId());
        documentMapper.clearCurrentVersion(job.getDocumentId(), job.getDocumentVersionId());
        requireOne(jobMapper.markFailed(
                job.getDocumentJobId(), workerId, failedStage, errorCode.retryable(),
                errorCode.code(), truncate(errorMessage)
        ), "mark job FAILED");
    }

    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public void markCancelled(DocumentJobEntity job, String workerId, String stage, String message) {
        versionMapper.forceFailed(job.getDocumentVersionId());
        documentMapper.clearCurrentVersion(job.getDocumentId(), job.getDocumentVersionId());
        requireOne(jobMapper.markCancelled(
                job.getDocumentJobId(), workerId, stage,
                IngestErrorCode.DOCUMENT_DELETED.code(), truncate(message)
        ), "mark job CANCELLED");
    }

    @Transactional(readOnly = true)
    public DocumentJobEntity findJob(UUID jobId) {
        return jobMapper.selectJob(jobId.toString());
    }

    private void requireOne(int affectedRows, String action) {
        if (affectedRows != 1) {
            throw new IngestException(
                    IngestErrorCode.JOB_STATE_CONFLICT,
                    "Expected one affected row while attempting to " + action + ", but got " + affectedRows
            );
        }
    }

    private String truncate(String message) {
        if (message == null || message.isBlank()) {
            return "No diagnostic message was provided";
        }
        return message.length() <= 4000 ? message : message.substring(0, 4000);
    }
}
