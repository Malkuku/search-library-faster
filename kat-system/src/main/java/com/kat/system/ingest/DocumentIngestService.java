package com.kat.system.ingest;

import com.kat.system.entity.DocumentJobEntity;
import com.kat.system.persistence.IngestPersistence;
import com.kat.system.persistence.InitialIngestCommand;
import com.kat.system.storage.LocalPdfStorage;
import com.kat.system.storage.StoredPdf;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.io.InputStream;
import java.util.Locale;
import java.util.UUID;

@Service
public class DocumentIngestService {

    private static final Logger log = LoggerFactory.getLogger(DocumentIngestService.class);

    private final LocalPdfStorage storage;
    private final IngestPersistence persistence;

    public DocumentIngestService(LocalPdfStorage storage, IngestPersistence persistence) {
        this.storage = storage;
        this.persistence = persistence;
    }

    public InitialIngestResponse createInitial(String title, MultipartFile file) {
        validateRequest(title, file);
        UUID documentId = UUID.randomUUID();
        UUID versionId = UUID.randomUUID();
        UUID sourceAssetId = UUID.randomUUID();
        UUID jobId = UUID.randomUUID();
        StoredPdf stored;
        try (InputStream input = file.getInputStream()) {
            stored = storage.store(documentId, versionId, file.getOriginalFilename(),
                    file.getContentType(), file.getSize(), input);
        } catch (IOException exception) {
            throw new IngestException(IngestErrorCode.STORAGE_WRITE_FAILED,
                    "Failed to read multipart PDF", exception);
        }

        try {
            persistence.createInitial(new InitialIngestCommand(
                    documentId,
                    versionId,
                    sourceAssetId,
                    jobId,
                    title.strip(),
                    stored.storageKey(),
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

    public JobStatusResponse getJob(UUID jobId) {
        DocumentJobEntity job = persistence.findJob(jobId);
        if (job == null) {
            throw new IngestException(IngestErrorCode.JOB_STATE_CONFLICT, "Document job not found: " + jobId);
        }
        return JobStatusResponse.from(job);
    }

    private void validateRequest(String title, MultipartFile file) {
        if (title == null || title.isBlank() || title.strip().length() > 500) {
            throw new IngestException(IngestErrorCode.INVALID_PDF,
                    "title must contain 1 to 500 non-blank characters");
        }
        if (file == null || file.isEmpty()) {
            throw new IngestException(IngestErrorCode.INVALID_PDF, "PDF file must not be empty");
        }
        String filename = file.getOriginalFilename();
        if (filename == null || filename.isBlank() || filename.length() > 1000
                || !filename.toLowerCase(Locale.ROOT).endsWith(".pdf")
                || !"application/pdf".equalsIgnoreCase(file.getContentType())) {
            throw new IngestException(IngestErrorCode.INVALID_PDF, "Only application/pdf files are accepted");
        }
        if (file.getSize() > LocalPdfStorage.MAX_PDF_BYTES) {
            throw new IngestException(IngestErrorCode.FILE_TOO_LARGE, "PDF exceeds the 50 MB limit");
        }
    }
}
