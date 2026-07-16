package com.kat.system.search;

import com.kat.system.ingest.IngestErrorCode;
import com.kat.system.ingest.IngestException;
import org.opensearch.client.opensearch.OpenSearchClient;
import org.opensearch.client.opensearch._types.OpenSearchException;
import org.opensearch.client.opensearch._types.FieldValue;
import org.opensearch.client.opensearch._types.Refresh;
import org.opensearch.client.opensearch.core.BulkRequest;
import org.opensearch.client.opensearch.core.BulkResponse;
import org.opensearch.client.opensearch.core.UpdateByQueryRequest;
import org.opensearch.client.opensearch.core.UpdateByQueryResponse;
import org.opensearch.client.opensearch.core.search.Hit;
import org.opensearch.client.opensearch.indices.ExistsRequest;
import org.opensearch.client.opensearch.indices.GetAliasRequest;
import org.opensearch.client.opensearch.indices.GetAliasResponse;
import org.opensearch.client.opensearch.indices.PutAliasRequest;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

import java.io.IOException;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;

@Component
public class OpenSearchProjectionGateway implements SearchProjectionGateway, SearchIndexGateway {

    private static final Logger log = LoggerFactory.getLogger(OpenSearchProjectionGateway.class);

    private final OpenSearchClient client;

    public OpenSearchProjectionGateway(OpenSearchClient client) {
        this.client = client;
    }

    @Override
    public void ensureIndex() {
        try {
            boolean exists = client.indices()
                    .exists(ExistsRequest.of(request -> request.index(OpenSearchProjectionMapping.INDEX)))
                    .value();
            if (!exists) {
                client.indices().create(request -> request
                        .index(OpenSearchProjectionMapping.INDEX)
                        .settings(OpenSearchProjectionMapping.settings())
                        .mappings(OpenSearchProjectionMapping.mappings()));
            }
            putAlias(OpenSearchProjectionMapping.INDEX, true);
            markOtherAliasIndicesReadOnly();
        } catch (IOException | OpenSearchException exception) {
            throw failure("Failed to create or validate OpenSearch chunk index", exception);
        }
    }

    private void markOtherAliasIndicesReadOnly() throws IOException {
        GetAliasResponse aliases;
        try {
            aliases = client.indices().getAlias(GetAliasRequest.of(request -> request.name(OpenSearchProjectionMapping.ALIAS)));
        } catch (OpenSearchException exception) {
            if (exception.status() == 404) {
                log.warn("OpenSearch alias was not found while normalizing write index metadata. alias={}, writeIndex={}",
                        OpenSearchProjectionMapping.ALIAS, OpenSearchProjectionMapping.INDEX);
                return;
            }
            throw exception;
        }
        for (String index : aliases.result().keySet()) {
            if (OpenSearchProjectionMapping.INDEX.equals(index)) {
                continue;
            }
            putAlias(index, false);
        }
    }

    private void putAlias(String index, boolean writeIndex) throws IOException {
        client.indices().putAlias(PutAliasRequest.of(request -> request
                .index(index)
                .name(OpenSearchProjectionMapping.ALIAS)
                .isWriteIndex(writeIndex)));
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

    @Override
    public List<SearchIndexHit> search(String query, int candidateLimit) {
        try {
            org.opensearch.client.opensearch.core.SearchResponse<Map> response = client.search(request -> request
                            .index(OpenSearchProjectionMapping.ALIAS)
                            .size(candidateLimit)
                            .query(searchQuery -> searchQuery.bool(bool -> bool
                                    .filter(filter -> filter.term(term -> term
                                            .field("isPublished")
                                            .value(FieldValue.of(true))))
                                    .must(must -> must.multiMatch(multi -> multi
                                            .query(query)
                                            .fields(List.of("title^4", "content", "content.cjk^0.2"))))))
                            .highlight(highlight -> highlight
                                    .preTags("<em>")
                                    .postTags("</em>")
                                    .fields("content", field -> field
                                            .fragmentSize(180)
                                            .numberOfFragments(1))),
                    Map.class);
            List<SearchIndexHit> hits = new ArrayList<>(response.hits().hits().size());
            for (Hit<Map> hit : response.hits().hits()) {
                Map source = hit.source();
                if (source == null) {
                    continue;
                }
                List<String> highlights = hit.highlight() == null
                        ? List.of()
                        : hit.highlight().getOrDefault("content", List.of());
                String snippet = highlights.isEmpty() ? null : highlights.getFirst();
                hits.add(new SearchIndexHit(
                        uuidValue(source, "contentChunkId"),
                        uuidValue(source, "documentId"),
                        uuidValue(source, "documentVersionId"),
                        hit.score() == null ? 0.0D : hit.score(),
                        stringValue(source, "content"),
                        snippet,
                        highlights,
                        integerValue(source, "pageNumber"),
                        stringValue(source, "anchorId"),
                        stringListValue(source, "structurePath"),
                        integerValue(source, "ordinal") == null ? 0 : integerValue(source, "ordinal")));
            }
            return hits;
        } catch (IOException exception) {
            throw new SearchException(SearchErrorCode.OPENSEARCH_SEARCH_FAILED,
                    "Failed to search OpenSearch chunk projections", exception);
        }
    }

    private boolean positive(Long value) {
        return value != null && value > 0;
    }

    private IngestException failure(String message, Exception cause) {
        return new IngestException(IngestErrorCode.OPENSEARCH_FAILED, message, cause);
    }

    private UUID uuidValue(Map source, String field) {
        return UUID.fromString(stringValue(source, field));
    }

    private String stringValue(Map source, String field) {
        Object value = source.get(field);
        return value == null ? null : value.toString();
    }

    private Integer integerValue(Map source, String field) {
        Object value = source.get(field);
        if (value instanceof Number number) {
            return number.intValue();
        }
        return value == null ? null : Integer.valueOf(value.toString());
    }

    private List<String> stringListValue(Map source, String field) {
        Object value = source.get(field);
        if (value instanceof List<?> list) {
            return list.stream()
                    .map(item -> item == null ? "" : item.toString())
                    .filter(item -> !item.isBlank())
                    .toList();
        }
        if (value == null || value.toString().isBlank()) {
            return List.of();
        }
        return List.of(value.toString());
    }
}
