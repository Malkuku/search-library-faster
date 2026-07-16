package com.kat.system.ingest;

import com.kat.system.config.WorkerProperties;
import com.kat.system.document.chunk.ChunkingResult;
import com.kat.system.document.chunk.DocumentChunker;
import com.kat.system.document.chunk.PageText;
import com.kat.system.document.chunk.SourceBlock;
import com.kat.system.document.docx.DocxBlockParser;
import com.kat.system.document.pdf.PdfPageParser;
import com.kat.system.document.richtext.HtmlBlockParser;
import com.kat.system.document.richtext.MarkdownBlockParser;
import com.kat.system.entity.DocumentJobEntity;
import com.kat.system.persistence.IngestContext;
import com.kat.system.persistence.IngestPersistence;
import com.kat.system.search.SearchChunkProjection;
import com.kat.system.search.SearchProjectionGateway;
import com.kat.system.storage.LocalPdfStorage;
import org.springframework.stereotype.Service;

import java.io.InputStream;
import java.util.List;
import java.util.UUID;

@Service
public class IngestJobProcessor {

    private final IngestPersistence persistence;
    private final LocalPdfStorage storage;
    private final PdfPageParser parser;
    private final DocxBlockParser docxParser;
    private final HtmlBlockParser htmlParser;
    private final MarkdownBlockParser markdownParser;
    private final DocumentChunker chunker;
    private final SearchProjectionGateway projections;
    private final long leaseSeconds;

    public IngestJobProcessor(IngestPersistence persistence,
                              LocalPdfStorage storage,
                              PdfPageParser parser,
                              DocxBlockParser docxParser,
                              HtmlBlockParser htmlParser,
                              MarkdownBlockParser markdownParser,
                              DocumentChunker chunker,
                              SearchProjectionGateway projections,
                              WorkerProperties workerProperties) {
        this.persistence = persistence;
        this.storage = storage;
        this.parser = parser;
        this.docxParser = docxParser;
        this.htmlParser = htmlParser;
        this.markdownParser = markdownParser;
        this.chunker = chunker;
        this.projections = projections;
        this.leaseSeconds = workerProperties.getLeaseDuration().toSeconds();
    }

    public void process(DocumentJobEntity job, String workerId) {
        String stage = "VALIDATING_SOURCE";
        try {
            updateStage(job, workerId, stage);
            IngestContext context = activeContext(job);
            UUID documentId = UUID.fromString(context.getDocumentId());
            UUID versionId = UUID.fromString(context.getDocumentVersionId());
            persistence.prepareVersionForProcessing(documentId, versionId);

            stage = parsingStage(context);
            updateStage(job, workerId, stage);
            List<SourceBlock> blocks = parse(context);

            stage = "CHUNKING";
            updateStage(job, workerId, stage);
            ChunkingResult chunking = chunker.chunkBlocks(versionId, blocks);

            stage = "PERSISTING_CHUNKS";
            updateStage(job, workerId, stage);
            persistence.persistChunks(documentId, versionId, chunking.extractedText(), chunking.chunks());
            ensureNotDeleted(job);

            stage = "STAGING_INDEX";
            updateStage(job, workerId, stage);
            projections.ensureIndex();
            List<SearchChunkProjection> searchChunks = chunking.chunks().stream()
                    .map(chunk -> SearchChunkProjection.from(
                            documentId, context.getTitle(), context.getSourceType(), chunk))
                    .toList();
            projections.stage(searchChunks);

            stage = "VERIFYING_INDEX";
            updateStage(job, workerId, stage);
            long stagedCount = projections.countStaged(versionId);
            if (stagedCount != searchChunks.size()) {
                throw new IngestException(
                        IngestErrorCode.INDEX_COUNT_MISMATCH,
                        "Expected " + searchChunks.size() + " staged chunks but found " + stagedCount
                );
            }
            ensureNotDeleted(job);

            stage = "ACTIVATING_VERSION";
            updateStage(job, workerId, stage);
            persistence.markReadyAndCurrent(documentId, versionId);
            ensureNotDeleted(job);

            stage = "PUBLISHING_INDEX";
            updateStage(job, workerId, stage);
            projections.publish(versionId, searchChunks.size());
            long publishedCount = projections.countPublished(versionId);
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
        IngestContext context = persistence.loadContext(UUID.fromString(job.getDocumentVersionId()));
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
        persistence.updateStage(UUID.fromString(job.getDocumentJobId()), workerId, stage, leaseSeconds);
    }

    private String parsingStage(IngestContext context) {
        return switch (context.getSourceType()) {
            case "PDF" -> "PARSING_PDF";
            case "DOCX" -> "PARSING_DOCX";
            case "RICH_TEXT" -> "PARSING_RICH_TEXT";
            default -> "PARSING_SOURCE";
        };
    }

    private List<SourceBlock> parse(IngestContext context) throws Exception {
        return switch (context.getSourceType()) {
            case "PDF" -> {
                try (InputStream input = storage.open(context.getStorageKey())) {
                    List<PageText> pages = parser.parse(input);
                    yield pages.stream().map(PageText::toSourceBlock).toList();
                }
            }
            case "DOCX" -> {
                try (InputStream input = storage.open(context.getStorageKey())) {
                    yield docxParser.parse(input);
                }
            }
            case "RICH_TEXT" -> parseRichText(context);
            default -> throw new IngestException(IngestErrorCode.UNEXPECTED_ERROR,
                    "Unsupported source type: " + context.getSourceType());
        };
    }

    private List<SourceBlock> parseRichText(IngestContext context) {
        if ("text/html".equalsIgnoreCase(context.getMediaType())) {
            return htmlParser.parse(context.getSourceContent());
        }
        if ("text/markdown".equalsIgnoreCase(context.getMediaType())) {
            return markdownParser.parse(context.getSourceContent());
        }
        throw new IngestException(IngestErrorCode.INVALID_RICH_TEXT,
                "Unsupported rich text media type: " + context.getMediaType());
    }
}
