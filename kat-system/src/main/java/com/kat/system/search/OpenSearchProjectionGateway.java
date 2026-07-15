package com.kat.system.search;

import com.kat.system.ingest.IngestErrorCode;
import com.kat.system.ingest.IngestException;
import org.opensearch.client.opensearch.OpenSearchClient;
import org.opensearch.client.opensearch._types.FieldValue;
import org.opensearch.client.opensearch._types.Refresh;
import org.opensearch.client.opensearch.core.BulkRequest;
import org.opensearch.client.opensearch.core.BulkResponse;
import org.opensearch.client.opensearch.core.UpdateByQueryRequest;
import org.opensearch.client.opensearch.core.UpdateByQueryResponse;
import org.springframework.stereotype.Component;

import java.io.IOException;
import java.util.List;
import java.util.UUID;

@Component
public class OpenSearchProjectionGateway implements SearchProjectionGateway {

    private final OpenSearchClient client;

    public OpenSearchProjectionGateway(OpenSearchClient client) {
        this.client = client;
    }

    @Override
    public void ensureIndex() {
        try {
            boolean exists = client.indices().exists(request -> request.index(OpenSearchProjectionMapping.INDEX)).value();
            if (!exists) {
                client.indices().create(request -> request
                        .index(OpenSearchProjectionMapping.INDEX)
                        .settings(OpenSearchProjectionMapping.settings())
                        .mappings(OpenSearchProjectionMapping.mappings()));
            }
            client.indices().putAlias(request -> request
                    .index(OpenSearchProjectionMapping.INDEX)
                    .name(OpenSearchProjectionMapping.ALIAS));
        } catch (IOException exception) {
            throw failure("Failed to create or validate OpenSearch chunk index", exception);
        }
    }

    @Override
    public void stage(List<SearchChunkProjection> projections) {
        BulkRequest.Builder bulk = new BulkRequest.Builder();
        projections.forEach(projection -> bulk.operations(operation -> operation.index(index -> index
                .index(OpenSearchProjectionMapping.ALIAS)
                .id(projection.contentChunkId().toString())
                .document(projection.document()))));
        try {
            BulkResponse response = client.bulk(bulk.build());
            if (response.errors()) {
                String reason = response.items().stream()
                        .filter(item -> item.error() != null)
                        .map(item -> item.error().reason())
                        .findFirst()
                        .orElse("unknown bulk item failure");
                throw new IngestException(IngestErrorCode.OPENSEARCH_FAILED,
                        "OpenSearch staging bulk failed: " + reason);
            }
            client.indices().refresh(request -> request.index(OpenSearchProjectionMapping.ALIAS));
        } catch (IOException exception) {
            throw failure("Failed to stage OpenSearch projections", exception);
        }
    }

    @Override
    public long countStaged(UUID versionId) {
        try {
            return client.count(request -> request
                    .index(OpenSearchProjectionMapping.ALIAS)
                    .query(query -> query.bool(bool -> {
                        bool.must(must -> must.term(term -> term
                                .field("documentVersionId")
                                .value(FieldValue.of(versionId.toString()))));
                        bool.must(must -> must.term(term -> term
                                .field("isPublished")
                                .value(FieldValue.of(false))));
                        return bool;
                    }))).count();
        } catch (IOException exception) {
            throw failure("Failed to count staged OpenSearch projections", exception);
        }
    }

    @Override
    public void publish(UUID versionId, long expectedCount) {
        try {
            UpdateByQueryRequest request = UpdateByQueryRequest.of(builder -> builder
                    .index(OpenSearchProjectionMapping.ALIAS)
                    .query(query -> query.bool(bool -> {
                        bool.must(must -> must.term(term -> term
                                .field("documentVersionId").value(FieldValue.of(versionId.toString()))));
                        bool.must(must -> must.term(term -> term
                                .field("isPublished").value(FieldValue.of(false))));
                        return bool;
                    }))
                    .script(script -> script.inline(inline -> inline.source("ctx._source.isPublished = true")))
                    .refresh(Refresh.True));
            UpdateByQueryResponse response = client.updateByQuery(request);
            if (!response.failures().isEmpty() || positive(response.versionConflicts())) {
                throw new IngestException(IngestErrorCode.OPENSEARCH_FAILED,
                        "OpenSearch publish reported failures or version conflicts");
            }
            long updated = response.updated() == null ? 0 : response.updated();
            if (updated != expectedCount) {
                throw new IngestException(IngestErrorCode.INDEX_COUNT_MISMATCH,
                        "Expected to publish " + expectedCount + " chunks but updated " + updated);
            }
        } catch (IOException exception) {
            throw failure("Failed to publish OpenSearch projections", exception);
        }
    }

    @Override
    public long countPublished(UUID versionId) {
        try {
            return client.count(request -> request
                    .index(OpenSearchProjectionMapping.ALIAS)
                    .query(query -> query.bool(bool -> {
                        bool.must(must -> must.term(term -> term
                                .field("documentVersionId")
                                .value(FieldValue.of(versionId.toString()))));
                        bool.must(must -> must.term(term -> term
                                .field("isPublished")
                                .value(FieldValue.of(true))));
                        return bool;
                    }))).count();
        } catch (IOException exception) {
            throw failure("Failed to count published OpenSearch projections", exception);
        }
    }

    private boolean positive(Long value) {
        return value != null && value > 0;
    }

    private IngestException failure(String message, Exception cause) {
        return new IngestException(IngestErrorCode.OPENSEARCH_FAILED, message, cause);
    }
}
