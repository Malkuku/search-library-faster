package com.kat.system.search;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.kat.system.mapper.DocumentMapper;
import org.junit.jupiter.api.Test;

import java.time.OffsetDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class SearchServiceTest {

    @Test
    void filtersHitsThatAreNotCurrentDocumentVersion() {
        UUID documentId = UUID.randomUUID();
        UUID currentVersionId = UUID.randomUUID();
        UUID staleVersionId = UUID.randomUUID();
        Fixture fixture = fixture(List.of(
                hit(documentId, staleVersionId, 9.0D, 0),
                hit(documentId, currentVersionId, 2.0D, 1)
        ), List.of(snapshot(documentId, currentVersionId, null)));

        SearchResponse response = fixture.service.search(new SearchRequest("合同", 1, 10));

        assertThat(response.documents()).hasSize(1);
        assertThat(response.documents().getFirst().chunks())
                .extracting(SearchChunkResult::documentVersionId)
                .containsExactly(currentVersionId);
    }

    @Test
    void filtersDeletedDocumentsAfterOpenSearchHit() {
        UUID deletedDocumentId = UUID.randomUUID();
        UUID deletedVersionId = UUID.randomUUID();
        UUID visibleDocumentId = UUID.randomUUID();
        UUID visibleVersionId = UUID.randomUUID();
        Fixture fixture = fixture(List.of(
                hit(deletedDocumentId, deletedVersionId, 10.0D, 0),
                hit(visibleDocumentId, visibleVersionId, 1.0D, 1)
        ), List.of(
                snapshot(deletedDocumentId, deletedVersionId, OffsetDateTime.now()),
                snapshot(visibleDocumentId, visibleVersionId, null)
        ));

        SearchResponse response = fixture.service.search(new SearchRequest("项目", 1, 10));

        assertThat(response.documents()).hasSize(1);
        assertThat(response.documents().getFirst().documentId()).isEqualTo(visibleDocumentId);
    }

    @Test
    void keepsOnlyTopThreeChunksAndDocumentScoreIsMaxChunkScore() {
        UUID documentId = UUID.randomUUID();
        UUID versionId = UUID.randomUUID();
        List<SearchIndexHit> hits = new ArrayList<>();
        hits.add(hit(documentId, versionId, 1.0D, 0));
        hits.add(hit(documentId, versionId, 8.0D, 1));
        hits.add(hit(documentId, versionId, 3.0D, 2));
        hits.add(hit(documentId, versionId, 2.0D, 3));
        Fixture fixture = fixture(hits, List.of(snapshot(documentId, versionId, null)));

        SearchResponse response = fixture.service.search(new SearchRequest("搜索", 1, 10));

        SearchDocumentResult document = response.documents().getFirst();
        assertThat(document.score()).isEqualTo(8.0D);
        assertThat(document.chunks()).hasSize(3);
        assertThat(document.chunks())
                .extracting(SearchChunkResult::ordinal)
                .containsExactly(1, 2, 3);
    }

    @Test
    void paginatesGroupedDocumentsInsteadOfDocumentChunks() {
        UUID documentId = UUID.randomUUID();
        UUID versionId = UUID.randomUUID();
        Fixture fixture = fixture(List.of(
                hit(documentId, versionId, 1.0D, 0),
                hit(documentId, versionId, 8.0D, 1),
                hit(documentId, versionId, 3.0D, 2)
        ), List.of(snapshot(documentId, versionId, null)));

        SearchResponse firstPage = fixture.service.search(new SearchRequest("搜索", 1, 1));
        SearchResponse secondPage = fixture.service.search(new SearchRequest("搜索", 2, 1));

        assertThat(firstPage.totalDocuments()).isEqualTo(1);
        assertThat(firstPage.documents()).hasSize(1);
        assertThat(firstPage.documents().getFirst().chunks()).hasSize(3);
        assertThat(secondPage.documents()).isEmpty();
    }

    @Test
    void acceptsPageNumAliasFromCommonPageQueryCallers() throws Exception {
        SearchRequest request = new ObjectMapper().readValue(
                "{\"query\":\"搜索\",\"pageNum\":1,\"pageSize\":1}",
                SearchRequest.class);

        assertThat(request.normalizedPage()).isEqualTo(1);
        assertThat(request.normalizedPageSize()).isEqualTo(1);
    }

    @Test
    void preservesAnchorAndStructurePathInChunkResults() {
        UUID documentId = UUID.randomUUID();
        UUID versionId = UUID.randomUUID();
        Fixture fixture = fixture(
                List.of(hit(documentId, versionId, 1.0D, 0, "sec-1", List.of("指南", "安装"))),
                List.of(snapshot(documentId, versionId, null)));

        SearchChunkResult chunk = fixture.service.search(new SearchRequest("安装", 1, 10))
                .documents().getFirst().chunks().getFirst();

        assertThat(chunk.pageNumber()).isEqualTo(1);
        assertThat(chunk.anchorId()).isEqualTo("sec-1");
        assertThat(chunk.structurePath()).containsExactly("指南", "安装");
    }

    @Test
    void validatesBlankQuery() {
        Fixture fixture = fixture(List.of(), List.of());

        assertThatThrownBy(() -> fixture.service.search(new SearchRequest("  ", 1, 10)))
                .isInstanceOfSatisfying(SearchException.class, exception ->
                        assertThat(exception.errorCode()).isEqualTo(SearchErrorCode.INVALID_SEARCH_REQUEST));
    }

    @Test
    void validatesPageSize() {
        Fixture fixture = fixture(List.of(), List.of());

        assertThatThrownBy(() -> fixture.service.search(new SearchRequest("合同", 1, 51)))
                .isInstanceOfSatisfying(SearchException.class, exception ->
                        assertThat(exception.errorCode()).isEqualTo(SearchErrorCode.INVALID_SEARCH_REQUEST));
    }

    @Test
    void handlesVeryLargePageWithoutOverflowingOffset() {
        UUID documentId = UUID.randomUUID();
        UUID versionId = UUID.randomUUID();
        Fixture fixture = fixture(
                List.of(hit(documentId, versionId, 1.0D, 0)),
                List.of(snapshot(documentId, versionId, null)));

        SearchResponse response = fixture.service.search(new SearchRequest("合同", Integer.MAX_VALUE, 10));

        assertThat(response.documents()).isEmpty();
        assertThat(response.totalDocuments()).isEqualTo(1);
    }

    private Fixture fixture(List<SearchIndexHit> hits, List<SearchDocumentSnapshot> snapshots) {
        SearchIndexGateway gateway = (query, candidateLimit) -> hits;
        DocumentMapper mapper = new FakeDocumentMapper(snapshots);
        return new Fixture(new SearchService(gateway, mapper));
    }

    private SearchIndexHit hit(UUID documentId, UUID versionId, double score, int ordinal) {
        return hit(documentId, versionId, score, ordinal, null, List.of());
    }

    private SearchIndexHit hit(UUID documentId, UUID versionId, double score, int ordinal,
                               String anchorId, List<String> structurePath) {
        return new SearchIndexHit(
                UUID.randomUUID(),
                documentId,
                versionId,
                score,
                "第 " + ordinal + " 个真实片段内容",
                null,
                List.of(),
                1,
                anchorId,
                structurePath,
                ordinal);
    }

    private SearchDocumentSnapshot snapshot(UUID documentId, UUID currentVersionId, OffsetDateTime deletedAt) {
        SearchDocumentSnapshot snapshot = new SearchDocumentSnapshot();
        snapshot.setDocumentId(documentId.toString());
        snapshot.setCurrentVersionId(currentVersionId.toString());
        snapshot.setTitle("测试文档");
        snapshot.setDeletedAt(deletedAt);
        snapshot.setSourceType("PDF");
        return snapshot;
    }

    private record Fixture(SearchService service) {
    }

    private record FakeDocumentMapper(List<SearchDocumentSnapshot> snapshots) implements DocumentMapper {

        @Override
        public int insertInitial(String documentId, String title) {
            throw new UnsupportedOperationException();
        }

        @Override
        public com.kat.system.entity.DocumentEntity selectDocument(String documentId) {
            throw new UnsupportedOperationException();
        }

        @Override
        public List<SearchDocumentSnapshot> selectSearchSnapshots(List<String> documentIds) {
            return snapshots.stream()
                    .filter(snapshot -> documentIds.contains(snapshot.getDocumentId()))
                    .toList();
        }

        @Override
        public int markCurrentVersion(String documentId, String versionId) {
            throw new UnsupportedOperationException();
        }

        @Override
        public int clearCurrentVersion(String documentId, String versionId) {
            throw new UnsupportedOperationException();
        }
    }
}
