package com.kat.system.search;

import java.util.List;
import java.util.UUID;

public interface SearchProjectionGateway {
    void ensureIndex();

    void stage(List<SearchChunkProjection> projections);

    long countStaged(UUID versionId);

    void publish(UUID versionId, long expectedCount);

    long countPublished(UUID versionId);
}
