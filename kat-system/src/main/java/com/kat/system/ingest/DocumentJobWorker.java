package com.kat.system.ingest;

import com.kat.system.config.WorkerProperties;
import com.kat.system.entity.DocumentJobEntity;
import com.kat.system.persistence.IngestPersistence;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.lang.management.ManagementFactory;
import java.util.UUID;

@Component
@ConditionalOnProperty(prefix = "app.ingest.worker", name = "enabled", havingValue = "true", matchIfMissing = true)
public class DocumentJobWorker {

    private static final Logger log = LoggerFactory.getLogger(DocumentJobWorker.class);

    private final IngestPersistence persistence;
    private final IngestJobProcessor processor;
    private final long leaseSeconds;
    private final String workerId;

    public DocumentJobWorker(IngestPersistence persistence,
                             IngestJobProcessor processor,
                             WorkerProperties properties) {
        this.persistence = persistence;
        this.processor = processor;
        this.leaseSeconds = properties.getLeaseDuration().toSeconds();
        this.workerId = ManagementFactory.getRuntimeMXBean().getName() + "-" + UUID.randomUUID();
    }

    @Scheduled(fixedDelayString = "${app.ingest.worker.poll-interval:2s}")
    public synchronized void pollOnce() {
        DocumentJobEntity job = persistence.claimNext(workerId, leaseSeconds);
        if (job == null) {
            return;
        }
        try {
            processor.process(job, workerId);
            persistence.markSucceeded(UUID.fromString(job.getDocumentJobId()), workerId);
            log.info("Ingest job succeeded. jobId={}, documentId={}, versionId={}",
                    job.getDocumentJobId(), job.getDocumentId(), job.getDocumentVersionId());
        } catch (JobExecutionFailure failure) {
            persistTerminalFailure(job, failure);
        } catch (RuntimeException unexpected) {
            JobExecutionFailure failure = new JobExecutionFailure(
                    "WORKER", IngestErrorCode.UNEXPECTED_ERROR,
                    "Unexpected worker failure before terminal state", unexpected
            );
            persistTerminalFailure(job, failure);
        }
    }

    private void persistTerminalFailure(DocumentJobEntity job, JobExecutionFailure failure) {
        try {
            if (failure.errorCode() == IngestErrorCode.DOCUMENT_DELETED) {
                persistence.markCancelled(job, workerId, failure.stage(), failure.getMessage());
                log.warn("Ingest job cancelled. jobId={}, stage={}, reason={}",
                        job.getDocumentJobId(), failure.stage(), failure.getMessage());
            } else {
                persistence.markFailed(job, workerId, failure.stage(), failure.errorCode(), failure.getMessage());
                log.error("Ingest job failed. jobId={}, stage={}, errorCode={}",
                        job.getDocumentJobId(), failure.stage(), failure.errorCode().code(), failure);
            }
        } catch (RuntimeException stateFailure) {
            stateFailure.addSuppressed(failure);
            log.error("Ingest failed and terminal state persistence also failed. jobId={}, stage={}, errorCode={}",
                    job.getDocumentJobId(), failure.stage(), failure.errorCode().code(), stateFailure);
            throw stateFailure;
        }
    }
}
