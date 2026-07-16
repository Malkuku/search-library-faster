package com.kat.system.ingest;

import com.kat.system.entity.DocumentJobEntity;
import com.kat.system.persistence.IngestPersistence;
import com.kat.system.persistence.InitialIngestCommand;
import com.kat.system.storage.LocalPdfStorage;
import com.kat.system.storage.SourceFileKind;
import com.kat.system.storage.StoredSource;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.UUID;

@Service
public class DocumentIngestService {

    private static final Logger log = LoggerFactory.getLogger(DocumentIngestService.class);
    private static final long MAX_RICH_TEXT_BYTES = 10L * 1024 * 1024;

    private final LocalPdfStorage storage;
    private final IngestPersistence persistence;

    public DocumentIngestService(LocalPdfStorage storage, IngestPersistence persistence) {
        this.storage = storage;
        this.persistence = persistence;
    }

    public InitialIngestResponse createInitial(String title, MultipartFile file) {
        SourceFileKind kind = validateFileRequest(title, file);
        UUID documentId = UUID.randomUUID();
        UUID versionId = UUID.randomUUID();
        UUID sourceAssetId = UUID.randomUUID();
        UUID jobId = UUID.randomUUID();
        StoredSource stored;
        try (InputStream input = file.getInputStream()) {
            stored = storage.store(documentId, versionId, kind, file.getOriginalFilename(),
                    file.getContentType(), file.getSize(), input);
        } catch (IOException exception) {
            throw new IngestException(IngestErrorCode.STORAGE_WRITE_FAILED,
                    "Failed to read multipart source file", exception);
        }

        try {
            persistence.createInitial(new InitialIngestCommand(
                    documentId,
                    versionId,
                    sourceAssetId,
                    jobId,
                    title.strip(),
                    kind.sourceType(),
                    kind.mediaType(),
                    stored.storageKey(),
                    null,
                    stored.sha256(),
                    file.getOriginalFilename(),
                    stored.byteSize(),
                    ProcessingIdentity.PROCESSING_CONFIG,
                    ProcessingIdentity.PROCESSING_CONFIG_HASH,
                    ProcessingIdentity.versionFingerprint(documentId, stored.sha256())
            ));
        } catch (RuntimeException databaseFailure) {
            try {
                storage.delete(stored.storageKey());
            } catch (RuntimeException cleanupFailure) {
                databaseFailure.addSuppressed(cleanupFailure);
                log.error("Database creation and stored PDF cleanup both failed. storageKey={}",
                        stored.storageKey(), cleanupFailure);
            }
            if (databaseFailure instanceof IngestException ingestException) {
                throw ingestException;
            }
            throw new IngestException(IngestErrorCode.DATABASE_WRITE_FAILED,
                    "Failed to create initial ingest records", databaseFailure);
        }
        return new InitialIngestResponse(documentId, versionId, jobId);
    }

    public InitialIngestResponse createInitialRichText(RichTextCreateRequest request) {
        if (request == null) {
            throw new IngestException(IngestErrorCode.INVALID_RICH_TEXT, "request body must not be empty");
        }
        validateTitle(request.title(), IngestErrorCode.INVALID_RICH_TEXT);
        RichTextContentFormat format = RichTextContentFormat.parse(request.contentFormat());
        if (format == null) {
            throw new IngestException(IngestErrorCode.INVALID_RICH_TEXT,
                    "contentFormat must be HTML or MARKDOWN");
        }
        if (request.content() == null || request.content().isBlank()) {
            throw new IngestException(IngestErrorCode.INVALID_RICH_TEXT, "content must not be blank");
        }
        byte[] contentBytes = request.content().getBytes(StandardCharsets.UTF_8);
        if (contentBytes.length > MAX_RICH_TEXT_BYTES) {
            throw new IngestException(IngestErrorCode.FILE_TOO_LARGE,
                    "Rich text content exceeds the 10 MB UTF-8 limit");
        }

        UUID documentId = UUID.randomUUID();
        UUID versionId = UUID.randomUUID();
        UUID sourceAssetId = UUID.randomUUID();
        UUID jobId = UUID.randomUUID();
        String sourceHash = ProcessingIdentity.sha256(contentBytes);
        try {
            persistence.createInitial(new InitialIngestCommand(
                    documentId,
                    versionId,
                    sourceAssetId,
                    jobId,
                    request.title().strip(),
                    "RICH_TEXT",
                    format.mediaType(),
                    null,
                    request.content(),
                    sourceHash,
                    null,
                    (long) contentBytes.length,
                    ProcessingIdentity.PROCESSING_CONFIG,
                    ProcessingIdentity.PROCESSING_CONFIG_HASH,
                    ProcessingIdentity.versionFingerprint(documentId, sourceHash)
            ));
        } catch (RuntimeException databaseFailure) {
            if (databaseFailure instanceof IngestException ingestException) {
                throw ingestException;
            }
            throw new IngestException(IngestErrorCode.DATABASE_WRITE_FAILED,
                    "Failed to create initial rich text ingest records", databaseFailure);
        }
        return new InitialIngestResponse(documentId, versionId, jobId);
    }

    public JobStatusResponse getJob(UUID jobId) {
        DocumentJobEntity job = persistence.findJob(jobId);
        if (job == null) {
            throw new IngestException(IngestErrorCode.JOB_STATE_CONFLICT, "Document job not found: " + jobId);
        }
        return JobStatusResponse.from(job);
    }

    private SourceFileKind validateFileRequest(String title, MultipartFile file) {
        validateTitle(title, IngestErrorCode.INVALID_PDF);
        if (file == null || file.isEmpty()) {
            throw new IngestException(IngestErrorCode.INVALID_PDF, "source file must not be empty");
        }
        String filename = file.getOriginalFilename();
        if (filename == null || filename.isBlank() || filename.length() > 1000) {
            throw new IngestException(IngestErrorCode.INVALID_PDF,
                    "source filename must contain 1 to 1000 characters");
        }
        SourceFileKind kind = SourceFileKind.from(filename, file.getContentType());
        if (kind == null) {
            throw new IngestException(IngestErrorCode.INVALID_PDF,
                    "Only application/pdf and DOCX files are accepted");
        }
        if (file.getSize() > LocalPdfStorage.MAX_PDF_BYTES) {
            throw new IngestException(IngestErrorCode.FILE_TOO_LARGE, "Source file exceeds the 50 MB limit");
        }
        return kind;
    }

    private void validateTitle(String title, IngestErrorCode errorCode) {
        if (title == null || title.isBlank() || title.strip().length() > 500) {
            throw new IngestException(errorCode,
                    "title must contain 1 to 500 non-blank characters");
        }
    }
}
