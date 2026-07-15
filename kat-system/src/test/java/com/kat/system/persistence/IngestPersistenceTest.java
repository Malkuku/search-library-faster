package com.kat.system.persistence;

import com.kat.system.entity.DocumentJobEntity;
import com.kat.system.ingest.IngestErrorCode;
import com.kat.system.mapper.ContentChunkMapper;
import com.kat.system.mapper.DocumentJobMapper;
import com.kat.system.mapper.DocumentMapper;
import com.kat.system.mapper.DocumentVersionMapper;
import com.kat.system.mapper.SourceAssetMapper;
import org.junit.jupiter.api.Test;

import java.util.UUID;

import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class IngestPersistenceTest {

    @Test
    void failureClearsCurrentVersionAndPersistsJobDiagnostics() {
        DocumentMapper documents = mock(DocumentMapper.class);
        DocumentVersionMapper versions = mock(DocumentVersionMapper.class);
        DocumentJobMapper jobs = mock(DocumentJobMapper.class);
        IngestPersistence persistence = new IngestPersistence(
                documents, versions, mock(SourceAssetMapper.class), mock(ContentChunkMapper.class), jobs);
        DocumentJobEntity job = new DocumentJobEntity();
        job.setDocumentJobId(UUID.randomUUID().toString());
        job.setDocumentId(UUID.randomUUID().toString());
        job.setDocumentVersionId(UUID.randomUUID().toString());
        when(jobs.markFailed(job.getDocumentJobId(), "worker", "PARSING_PDF", false,
                IngestErrorCode.PDF_NO_TEXT.code(), "no text")).thenReturn(1);

        persistence.markFailed(job, "worker", "PARSING_PDF", IngestErrorCode.PDF_NO_TEXT, "no text");

        verify(versions).forceFailed(job.getDocumentVersionId());
        verify(documents).clearCurrentVersion(job.getDocumentId(), job.getDocumentVersionId());
        verify(jobs).markFailed(job.getDocumentJobId(), "worker", "PARSING_PDF", false,
                IngestErrorCode.PDF_NO_TEXT.code(), "no text");
    }
}
