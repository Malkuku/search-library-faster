package com.kat.system.ingest;

import com.kat.system.config.WorkerProperties;
import com.kat.system.document.chunk.ChunkingResult;
import com.kat.system.document.chunk.ContentChunkDraft;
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
import com.kat.system.search.SearchProjectionGateway;
import com.kat.system.storage.LocalPdfStorage;
import org.junit.jupiter.api.Test;
import org.mockito.InOrder;

import java.io.ByteArrayInputStream;
import java.io.InputStream;
import java.time.OffsetDateTime;
import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class IngestJobProcessorTest {

    @Test
    void completesOnlyAfterStagingPublishingAndPublishedCountVerification() {
        Fixture fixture = fixture();
        when(fixture.projections.countStaged(fixture.versionId)).thenReturn(2L);
        when(fixture.projections.countPublished(fixture.versionId)).thenReturn(2L);

        fixture.processor.process(fixture.job, "worker-1");

        InOrder stages = inOrder(fixture.persistence);
        for (String stage : List.of("VALIDATING_SOURCE", "PARSING_PDF", "CHUNKING", "PERSISTING_CHUNKS",
                "STAGING_INDEX", "VERIFYING_INDEX", "ACTIVATING_VERSION", "PUBLISHING_INDEX")) {
            stages.verify(fixture.persistence).updateStage(
                    UUID.fromString(fixture.job.getDocumentJobId()), "worker-1", stage, 300L);
        }
        InOrder index = inOrder(fixture.projections);
        index.verify(fixture.projections).ensureIndex();
        index.verify(fixture.projections).stage(anyList());
        index.verify(fixture.projections).countStaged(fixture.versionId);
        index.verify(fixture.projections).publish(fixture.versionId, 2L);
        index.verify(fixture.projections).countPublished(fixture.versionId);
    }

    @Test
    void failsAtPublishingStageWhenPublishedCountIsPartial() {
        Fixture fixture = fixture();
        when(fixture.projections.countStaged(fixture.versionId)).thenReturn(2L);
        when(fixture.projections.countPublished(fixture.versionId)).thenReturn(1L);

        assertThatThrownBy(() -> fixture.processor.process(fixture.job, "worker-1"))
                .isInstanceOfSatisfying(JobExecutionFailure.class, failure -> {
                    org.assertj.core.api.Assertions.assertThat(failure.stage()).isEqualTo("PUBLISHING_INDEX");
                    org.assertj.core.api.Assertions.assertThat(failure.errorCode())
                            .isEqualTo(IngestErrorCode.INDEX_COUNT_MISMATCH);
                });

        verify(fixture.projections).publish(fixture.versionId, 2L);
        verify(fixture.projections).countPublished(fixture.versionId);
    }

    @Test
    void explicitlyCancelsWhenDocumentWasDeleted() {
        Fixture fixture = fixture();
        fixture.context.setDeletedAt(OffsetDateTime.now());

        assertThatThrownBy(() -> fixture.processor.process(fixture.job, "worker-1"))
                .isInstanceOfSatisfying(JobExecutionFailure.class, failure -> {
                    org.assertj.core.api.Assertions.assertThat(failure.stage()).isEqualTo("VALIDATING_SOURCE");
                    org.assertj.core.api.Assertions.assertThat(failure.errorCode())
                            .isEqualTo(IngestErrorCode.DOCUMENT_DELETED);
                });

        verify(fixture.storage, never()).open(anyString());
        verify(fixture.projections, never()).stage(anyList());
    }

    @Test
    void dispatchesDocxSourceToDocxParser() {
        Fixture fixture = fixture();
        fixture.context.setTitle("Contract DOCX");
        fixture.context.setSourceType("DOCX");
        fixture.context.setStorageKey("documents/source.docx");
        when(fixture.docxParser.parse(any(InputStream.class)))
                .thenReturn(List.of(SourceBlock.located("docx正文", null, List.of("第一章"))));
        when(fixture.projections.countStaged(fixture.versionId)).thenReturn(2L);
        when(fixture.projections.countPublished(fixture.versionId)).thenReturn(2L);

        fixture.processor.process(fixture.job, "worker-1");

        verify(fixture.storage).open("documents/source.docx");
        verify(fixture.docxParser).parse(any(InputStream.class));
        verify(fixture.parser, never()).parse(any(InputStream.class));
        verify(fixture.htmlParser, never()).parse(anyString());
        verify(fixture.markdownParser, never()).parse(anyString());
        verify(fixture.persistence).updateStage(
                UUID.fromString(fixture.job.getDocumentJobId()), "worker-1", "PARSING_DOCX", 300L);
    }

    @Test
    void dispatchesHtmlRichTextToHtmlParserWithoutStorage() {
        Fixture fixture = richTextFixture("text/html", "<h1>指南</h1><p id=\"p1\">正文</p>");
        when(fixture.htmlParser.parse(fixture.context.getSourceContent()))
                .thenReturn(List.of(SourceBlock.located("正文", "p1", List.of("指南"))));
        when(fixture.projections.countStaged(fixture.versionId)).thenReturn(2L);
        when(fixture.projections.countPublished(fixture.versionId)).thenReturn(2L);

        fixture.processor.process(fixture.job, "worker-1");

        verify(fixture.htmlParser).parse("<h1>指南</h1><p id=\"p1\">正文</p>");
        verify(fixture.storage, never()).open(anyString());
        verify(fixture.docxParser, never()).parse(any(InputStream.class));
        verify(fixture.markdownParser, never()).parse(anyString());
        verify(fixture.persistence).updateStage(
                UUID.fromString(fixture.job.getDocumentJobId()), "worker-1", "PARSING_RICH_TEXT", 300L);
    }

    @Test
    void dispatchesMarkdownRichTextToMarkdownParserWithoutStorage() {
        Fixture fixture = richTextFixture("text/markdown", "# 指南\n\n正文");
        when(fixture.markdownParser.parse(fixture.context.getSourceContent()))
                .thenReturn(List.of(SourceBlock.located("正文", null, List.of("指南"))));
        when(fixture.projections.countStaged(fixture.versionId)).thenReturn(2L);
        when(fixture.projections.countPublished(fixture.versionId)).thenReturn(2L);

        fixture.processor.process(fixture.job, "worker-1");

        verify(fixture.markdownParser).parse("# 指南\n\n正文");
        verify(fixture.storage, never()).open(anyString());
        verify(fixture.docxParser, never()).parse(any(InputStream.class));
        verify(fixture.htmlParser, never()).parse(anyString());
    }

    @Test
    void exposesParserFailureWithParsingStageAndErrorCode() {
        Fixture fixture = fixture();
        fixture.context.setSourceType("DOCX");
        fixture.context.setStorageKey("documents/source.docx");
        when(fixture.docxParser.parse(any(InputStream.class)))
                .thenThrow(new IngestException(IngestErrorCode.DOCX_PARSE_FAILED, "corrupt docx"));

        assertThatThrownBy(() -> fixture.processor.process(fixture.job, "worker-1"))
                .isInstanceOfSatisfying(JobExecutionFailure.class, failure -> {
                    assertThat(failure.stage()).isEqualTo("PARSING_DOCX");
                    assertThat(failure.errorCode()).isEqualTo(IngestErrorCode.DOCX_PARSE_FAILED);
                });

        verify(fixture.chunker, never()).chunkBlocks(any(), anyList());
        verify(fixture.projections, never()).stage(anyList());
    }

    private Fixture fixture() {
        UUID documentId = UUID.randomUUID();
        UUID versionId = UUID.randomUUID();
        DocumentJobEntity job = new DocumentJobEntity();
        job.setDocumentJobId(UUID.randomUUID().toString());
        job.setDocumentId(documentId.toString());
        job.setDocumentVersionId(versionId.toString());

        IngestContext context = new IngestContext();
        context.setDocumentId(documentId.toString());
        context.setDocumentVersionId(versionId.toString());
        context.setTitle("Contract PDF");
        context.setStorageKey("documents/source.pdf");
        context.setSourceType("PDF");

        IngestPersistence persistence = mock(IngestPersistence.class);
        LocalPdfStorage storage = mock(LocalPdfStorage.class);
        PdfPageParser parser = mock(PdfPageParser.class);
        DocxBlockParser docxParser = mock(DocxBlockParser.class);
        HtmlBlockParser htmlParser = mock(HtmlBlockParser.class);
        MarkdownBlockParser markdownParser = mock(MarkdownBlockParser.class);
        DocumentChunker chunker = mock(DocumentChunker.class);
        SearchProjectionGateway projections = mock(SearchProjectionGateway.class);
        when(persistence.loadContext(versionId)).thenReturn(context);
        when(storage.open(anyString())).thenReturn(new ByteArrayInputStream(new byte[]{1}));
        List<PageText> pages = List.of(new PageText(1, "alpha beta"));
        when(parser.parse(any(InputStream.class))).thenReturn(pages);
        List<ContentChunkDraft> chunks = List.of(
                new ContentChunkDraft(UUID.randomUUID(), versionId, "alpha", 0, 0, 5, 1),
                new ContentChunkDraft(UUID.randomUUID(), versionId, "beta", 1, 6, 10, 1)
        );
        when(chunker.chunkBlocks(eq(versionId), anyList())).thenReturn(new ChunkingResult("alpha beta", chunks));
        IngestJobProcessor processor = new IngestJobProcessor(
                persistence, storage, parser, docxParser, htmlParser, markdownParser,
                chunker, projections, new WorkerProperties());
        return new Fixture(documentId, versionId, job, context, persistence, storage, parser,
                docxParser, htmlParser, markdownParser, chunker, projections, processor);
    }

    private Fixture richTextFixture(String mediaType, String sourceContent) {
        Fixture fixture = fixture();
        fixture.context.setTitle("Rich text");
        fixture.context.setStorageKey(null);
        fixture.context.setSourceType("RICH_TEXT");
        fixture.context.setMediaType(mediaType);
        fixture.context.setSourceContent(sourceContent);
        return fixture;
    }

    private record Fixture(UUID documentId, UUID versionId, DocumentJobEntity job, IngestContext context,
                           IngestPersistence persistence, LocalPdfStorage storage, PdfPageParser parser,
                           DocxBlockParser docxParser, HtmlBlockParser htmlParser,
                           MarkdownBlockParser markdownParser, DocumentChunker chunker,
                           SearchProjectionGateway projections, IngestJobProcessor processor) {
    }
}
