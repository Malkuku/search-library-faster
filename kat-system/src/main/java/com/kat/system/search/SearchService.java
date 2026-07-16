package com.kat.system.search;

import com.kat.system.mapper.DocumentMapper;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.function.Function;
import java.util.stream.Collectors;

@Service
public class SearchService {

    private static final Logger log = LoggerFactory.getLogger(SearchService.class);
    static final int MAX_PAGE_SIZE = 50;
    static final int MAX_CHUNKS_PER_DOCUMENT = 3;
    private static final int MAX_CANDIDATE_HITS = 300;

    private final SearchIndexGateway indexGateway;
    private final DocumentMapper documentMapper;

    public SearchService(SearchIndexGateway indexGateway, DocumentMapper documentMapper) {
        this.indexGateway = indexGateway;
        this.documentMapper = documentMapper;
    }

    public SearchResponse search(SearchRequest request) {
        SearchRequest normalized = request == null ? new SearchRequest(null, null, null) : request;
        String query = validateQuery(normalized.query());
        int page = validatePage(normalized.normalizedPage());
        int pageSize = validatePageSize(normalized.normalizedPageSize());
        long requestedDocuments = (long) page * pageSize;
        int candidateLimit = (int) Math.min(MAX_CANDIDATE_HITS,
                Math.max(30L, requestedDocuments * MAX_CHUNKS_PER_DOCUMENT * 2L));

        List<SearchIndexHit> hits = indexGateway.search(query, candidateLimit);
        Map<UUID, SearchDocumentSnapshot> snapshots = loadSnapshots(hits);
        List<SearchDocumentResult> grouped = groupValidHits(hits, snapshots);
        long requestedOffset = (long) (page - 1) * pageSize;
        int fromIndex = requestedOffset >= grouped.size() ? grouped.size() : (int) requestedOffset;
        int toIndex = Math.min(fromIndex + pageSize, grouped.size());
        return new SearchResponse(query, page, pageSize, grouped.size(), grouped.subList(fromIndex, toIndex));
    }

    private String validateQuery(String query) {
        if (query == null || query.isBlank()) {
            throw new SearchException(SearchErrorCode.INVALID_SEARCH_REQUEST, "query must not be blank");
        }
        String stripped = query.strip();
        if (stripped.length() > 500) {
            throw new SearchException(SearchErrorCode.INVALID_SEARCH_REQUEST,
                    "query must contain at most 500 characters");
        }
        return stripped;
    }

    private int validatePage(int page) {
        if (page < 1) {
            throw new SearchException(SearchErrorCode.INVALID_SEARCH_REQUEST, "page must be greater than or equal to 1");
        }
        return page;
    }

    private int validatePageSize(int pageSize) {
        if (pageSize < 1 || pageSize > MAX_PAGE_SIZE) {
            throw new SearchException(SearchErrorCode.INVALID_SEARCH_REQUEST,
                    "pageSize must be between 1 and " + MAX_PAGE_SIZE);
        }
        return pageSize;
    }

    private Map<UUID, SearchDocumentSnapshot> loadSnapshots(List<SearchIndexHit> hits) {
        List<String> documentIds = hits.stream()
                .map(SearchIndexHit::documentId)
                .distinct()
                .map(UUID::toString)
                .toList();
        if (documentIds.isEmpty()) {
            return Map.of();
        }
        return documentMapper.selectSearchSnapshots(documentIds).stream()
                .collect(Collectors.toMap(snapshot -> UUID.fromString(snapshot.getDocumentId()), Function.identity()));
    }

    private List<SearchDocumentResult> groupValidHits(List<SearchIndexHit> hits,
                                                      Map<UUID, SearchDocumentSnapshot> snapshots) {
        Map<UUID, MutableDocumentResult> documents = new LinkedHashMap<>();
        int missingDocument = 0;
        int deletedDocument = 0;
        int staleVersion = 0;
        for (SearchIndexHit hit : hits) {
            SearchDocumentSnapshot snapshot = snapshots.get(hit.documentId());
            if (snapshot == null) {
                missingDocument++;
                continue;
            }
            if (snapshot.getDeletedAt() != null) {
                deletedDocument++;
                continue;
            }
            if (snapshot.getCurrentVersionId() == null
                    || !snapshot.getCurrentVersionId().equals(hit.documentVersionId().toString())) {
                staleVersion++;
                continue;
            }
            documents.computeIfAbsent(hit.documentId(), ignored -> new MutableDocumentResult(hit.documentId(), snapshot))
                    .add(hit);
        }
        if (missingDocument + deletedDocument + staleVersion > 0) {
            log.debug("Filtered OpenSearch hits after PostgreSQL validation. totalHits={}, missingDocument={}, "
                            + "deletedDocument={}, staleVersion={}, acceptedDocuments={}",
                    hits.size(), missingDocument, deletedDocument, staleVersion, documents.size());
        }
        return documents.values().stream()
                .map(MutableDocumentResult::toResult)
                .sorted(Comparator.comparingDouble(SearchDocumentResult::score).reversed())
                .toList();
    }

    private static String fallbackSnippet(SearchIndexHit hit) {
        if (hit.snippet() != null && !hit.snippet().isBlank()) {
            return hit.snippet();
        }
        String content = hit.content() == null ? "" : hit.content().strip();
        if (content.length() <= 180) {
            return content;
        }
        return content.substring(0, 180);
    }

    private static final class MutableDocumentResult {
        private final UUID documentId;
        private final SearchDocumentSnapshot snapshot;
        private final List<SearchIndexHit> chunks = new ArrayList<>();
        private double score;

        private MutableDocumentResult(UUID documentId, SearchDocumentSnapshot snapshot) {
            this.documentId = documentId;
            this.snapshot = snapshot;
        }

        private void add(SearchIndexHit hit) {
            score = Math.max(score, hit.score());
            chunks.add(hit);
        }

        private SearchDocumentResult toResult() {
            List<SearchChunkResult> results = chunks.stream()
                    .sorted(Comparator.comparingDouble(SearchIndexHit::score).reversed())
                    .limit(MAX_CHUNKS_PER_DOCUMENT)
                    .map(hit -> new SearchChunkResult(
                            hit.contentChunkId(),
                            hit.documentVersionId(),
                            hit.score(),
                            fallbackSnippet(hit),
                            hit.highlights() == null ? List.of() : hit.highlights(),
                            hit.pageNumber(),
                            hit.anchorId(),
                            hit.structurePath() == null ? List.of() : hit.structurePath(),
                            hit.ordinal()))
                    .toList();
            return new SearchDocumentResult(documentId, snapshot.getTitle(), snapshot.getSourceType(), score, results);
        }
    }
}
