package com.kat.system.ingest;

import com.kat.system.config.WorkerProperties;
import com.kat.system.document.chunk.ChunkingResult;
import com.kat.system.document.chunk.DocumentChunker;
import com.kat.system.document.chunk.PageText;
import com.kat.system.document.pdf.PdfPageParser;
import com.kat.system.entity.DocumentJobEntity;
import com.kat.system.persistence.IngestContext;
import com.kat.system.persistence.IngestPersistence;
import com.kat.system.search.SearchChunkProjection;
import com.kat.system.search.SearchProjectionGateway;
import com.kat.system.storage.LocalPdfStorage;
import org.springframework.stereotype.Service;

import java.io.InputStream;
import java.util.List;

@Service
public class IngestJobProcessor {

    private final IngestPersistence persistence;
    private final LocalPdfStorage storage;
    private final PdfPageParser parser;
    private final DocumentChunker chunker;
    private final SearchProjectionGateway projections;
    private final long leaseSeconds;

    public IngestJobProcessor(IngestPersistence persistence,
                              LocalPdfStorage storage,
                              PdfPageParser parser,
                              DocumentChunker chunker,
                              SearchProjectionGateway projections,
                              WorkerProperties workerProperties) {
        this.persistence = persistence;
        this.storage = storage;
        this.parser = parser;
        this.chunker = chunker;
        this.projections = projections;
        this.leaseSeconds = workerProperties.getLeaseDuration().toSeconds();
    }

    public void process(DocumentJobEntity job, String workerId) {
        String stage = "VALIDATING_SOURCE";
        try {
            updateStage(job, workerId, stage);
            IngestContext context = activeContext(job);
            persistence.prepareVersionForProcessing(context.getDocumentId(), context.getDocumentVersionId());

            stage = "PARSING_PDF";
            updateStage(job, workerId, stage);
            List<PageText> pages;
            try (InputStream input = storage.open(context.getStorageKey())) {
                pages = parser.parse(input);
            }

            stage = "CHUNKING";
            updateStage(job, workerId, stage);
            ChunkingResult chunking = chunker.chunk(context.getDocumentVersionId(), pages);

            stage = "PERSISTING_CHUNKS";
            updateStage(job, workerId, stage);
            persistence.persistChunks(context.getDocumentId(), context.getDocumentVersionId(),
                    chunking.extractedText(), chunking.chunks());
            ensureNotDeleted(job);

            stage = "STAGING_INDEX";
            updateStage(job, workerId, stage);
            projections.ensureIndex();
            List<SearchChunkProjection> searchChunks = chunking.chunks().stream()
                    .map(chunk -> SearchChunkProjection.from(
                            context.getDocumentId(), context.getTitle(), context.getSourceType(), chunk))
                    .toList();
            projections.stage(searchChunks);

            stage = "VERIFYING_INDEX";
            updateStage(job, workerId, stage);
            long stagedCount = projections.countStaged(context.getDocumentVersionId());
            if (stagedCount != searchChunks.size()) {
                throw new IngestException(
                        IngestErrorCode.INDEX_COUNT_MISMATCH,
                        "Expected " + searchChunks.size() + " staged chunks but found " + stagedCount
                );
            }
            ensureNotDeleted(job);

            stage = "ACTIVATING_VERSION";
            updateStage(job, workerId, stage);
            persistence.markReadyAndCurrent(context.getDocumentId(), context.getDocumentVersionId());
            ensureNotDeleted(job);

            stage = "PUBLISHING_INDEX";
            updateStage(job, workerId, stage);
            projections.publish(context.getDocumentVersionId(), searchChunks.size());
            long publishedCount = projections.countPublished(context.getDocumentVersionId());
            if (publishedCount != searchChunks.size()) {
                throw new IngestException(
                        IngestErrorCode.INDEX_COUNT_MISMATCH,
                        "Expected " + searchChunks.size() + " published chunks but found " + publishedCount
                );
            }
        } catch (IngestException exception) {
            throw new JobExecutionFailure(stage, exception.errorCode(), exception.getMessage(), exception);
        } catch (Exception exception) {
            throw new JobExecutionFailure(stage, IngestErrorCode.UNEXPECTED_ERROR,
                    "Unexpected ingest failure at stage " + stage, exception);
        }
    }

    private IngestContext activeContext(DocumentJobEntity job) {
        IngestContext context = persistence.loadContext(job.getDocumentVersionId());
        if (context.getDeletedAt() != null) {
            throw new IngestException(IngestErrorCode.DOCUMENT_DELETED,
                    "Document " + context.getDocumentId() + " was deleted before ingest could continue");
        }
        return context;
    }

    private void ensureNotDeleted(DocumentJobEntity job) {
        activeContext(job);
    }

    private void updateStage(DocumentJobEntity job, String workerId, String stage) {
        persistence.updateStage(job.getDocumentJobId(), workerId, stage, leaseSeconds);
    }
}
