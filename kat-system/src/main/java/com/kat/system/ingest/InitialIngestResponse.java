package com.kat.system.ingest;

import java.util.UUID;

public record InitialIngestResponse(UUID documentId, UUID versionId, UUID jobId) {
}
