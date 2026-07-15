package com.kat.system.ingest;

import com.kat.system.config.WorkerProperties;
import com.kat.system.entity.DocumentJobEntity;
import com.kat.system.persistence.IngestPersistence;
import org.junit.jupiter.api.Test;

import java.util.UUID;

import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class DocumentJobWorkerTest {

    @Test
    void marksSuccessfulProcessingAsSucceeded() {
        IngestPersistence persistence = mock(IngestPersistence.class);
        IngestJobProcessor processor = mock(IngestJobProcessor.class);
        DocumentJobEntity job = job();
        when(persistence.claimNext(anyString(), eq(300L))).thenReturn(job);
        DocumentJobWorker worker = new DocumentJobWorker(persistence, processor, new WorkerProperties());

        worker.pollOnce();

        verify(processor).process(eq(job), anyString());
        verify(persistence).markSucceeded(eq(UUID.fromString(job.getDocumentJobId())), anyString());
    }

    @Test
    void persistsStableFailureStateWhenProcessingFails() {
        IngestPersistence persistence = mock(IngestPersistence.class);
        IngestJobProcessor processor = mock(IngestJobProcessor.class);
        DocumentJobEntity job = job();
        when(persistence.claimNext(anyString(), eq(300L))).thenReturn(job);
        doThrow(new JobExecutionFailure("STAGING_INDEX", IngestErrorCode.OPENSEARCH_FAILED,
                "cluster unavailable", new RuntimeException("network")))
                .when(processor).process(eq(job), anyString());
        DocumentJobWorker worker = new DocumentJobWorker(persistence, processor, new WorkerProperties());

        worker.pollOnce();

        verify(persistence).markFailed(eq(job), anyString(), eq("STAGING_INDEX"),
                eq(IngestErrorCode.OPENSEARCH_FAILED), eq("cluster unavailable"));
    }

    @Test
    void persistsCancellationWhenDocumentWasDeleted() {
        IngestPersistence persistence = mock(IngestPersistence.class);
        IngestJobProcessor processor = mock(IngestJobProcessor.class);
        DocumentJobEntity job = job();
        when(persistence.claimNext(anyString(), eq(300L))).thenReturn(job);
        doThrow(new JobExecutionFailure("ACTIVATING_VERSION", IngestErrorCode.DOCUMENT_DELETED,
                "document deleted", new RuntimeException("deleted")))
                .when(processor).process(eq(job), anyString());
        DocumentJobWorker worker = new DocumentJobWorker(persistence, processor, new WorkerProperties());

        worker.pollOnce();

        verify(persistence).markCancelled(eq(job), anyString(), eq("ACTIVATING_VERSION"),
                eq("document deleted"));
    }

    private DocumentJobEntity job() {
        DocumentJobEntity job = new DocumentJobEntity();
        job.setDocumentJobId(UUID.randomUUID().toString());
        job.setDocumentId(UUID.randomUUID().toString());
        job.setDocumentVersionId(UUID.randomUUID().toString());
        return job;
    }
}
