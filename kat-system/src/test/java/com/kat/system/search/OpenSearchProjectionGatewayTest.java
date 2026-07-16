package com.kat.system.search;

import com.kat.system.ingest.IngestErrorCode;
import com.kat.system.ingest.IngestException;
import org.junit.jupiter.api.Test;
import org.opensearch.client.opensearch.OpenSearchClient;
import org.opensearch.client.opensearch.core.UpdateByQueryRequest;
import org.opensearch.client.opensearch.core.UpdateByQueryResponse;
import org.opensearch.client.opensearch.indices.AliasDefinition;
import org.opensearch.client.opensearch.indices.ExistsRequest;
import org.opensearch.client.opensearch.indices.GetAliasRequest;
import org.opensearch.client.opensearch.indices.GetAliasResponse;
import org.opensearch.client.opensearch.indices.OpenSearchIndicesClient;
import org.opensearch.client.opensearch.indices.PutAliasRequest;
import org.opensearch.client.opensearch.indices.get_alias.IndexAliases;
import org.opensearch.client.transport.endpoints.BooleanResponse;

import java.io.IOException;
import java.util.Collections;
import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentCaptor.forClass;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class OpenSearchProjectionGatewayTest {

    @Test
    void rejectsPartialPublishResponse() throws IOException {
        OpenSearchClient client = mock(OpenSearchClient.class);
        when(client.updateByQuery(any(UpdateByQueryRequest.class))).thenReturn(response(1L, 0L));
        OpenSearchProjectionGateway gateway = new OpenSearchProjectionGateway(client);

        assertThatThrownBy(() -> gateway.publish(UUID.randomUUID(), 2L))
                .isInstanceOfSatisfying(IngestException.class, failure ->
                        org.assertj.core.api.Assertions.assertThat(failure.errorCode())
                                .isEqualTo(IngestErrorCode.INDEX_COUNT_MISMATCH));
    }

    @Test
    void rejectsPublishVersionConflictsEvenWhenUpdatedCountMatches() throws IOException {
        OpenSearchClient client = mock(OpenSearchClient.class);
        when(client.updateByQuery(any(UpdateByQueryRequest.class))).thenReturn(response(2L, 1L));
        OpenSearchProjectionGateway gateway = new OpenSearchProjectionGateway(client);

        assertThatThrownBy(() -> gateway.publish(UUID.randomUUID(), 2L))
                .isInstanceOfSatisfying(IngestException.class, failure ->
                        org.assertj.core.api.Assertions.assertThat(failure.errorCode())
                                .isEqualTo(IngestErrorCode.OPENSEARCH_FAILED));
    }

    @Test
    void marksCurrentAliasTargetAsWriteIndexAndExistingTargetsReadOnly() throws IOException {
        OpenSearchClient client = mock(OpenSearchClient.class);
        OpenSearchIndicesClient indices = mock(OpenSearchIndicesClient.class);
        when(client.indices()).thenReturn(indices);
        when(indices.exists(any(ExistsRequest.class))).thenReturn(new BooleanResponse(true));
        when(indices.getAlias(any(GetAliasRequest.class))).thenReturn(aliasResponse());
        OpenSearchProjectionGateway gateway = new OpenSearchProjectionGateway(client);

        gateway.ensureIndex();

        org.mockito.ArgumentCaptor<PutAliasRequest> aliases = forClass(PutAliasRequest.class);
        verify(indices, org.mockito.Mockito.times(2)).putAlias(aliases.capture());
        List<PutAliasRequest> requests = aliases.getAllValues();
        PutAliasRequest current = requests.get(0);
        PutAliasRequest legacy = requests.get(1);
        assertThat(current.index()).containsExactly(OpenSearchProjectionMapping.INDEX);
        assertThat(current.name()).isEqualTo(OpenSearchProjectionMapping.ALIAS);
        assertThat(current.isWriteIndex()).isTrue();
        assertThat(legacy.index()).containsExactly("library-chunks-v1");
        assertThat(legacy.name()).isEqualTo(OpenSearchProjectionMapping.ALIAS);
        assertThat(legacy.isWriteIndex()).isFalse();
    }

    private UpdateByQueryResponse response(long updated, long versionConflicts) {
        return UpdateByQueryResponse.of(builder -> builder
                .updated(updated)
                .versionConflicts(versionConflicts)
                .failures(Collections.emptyList()));
    }

    private GetAliasResponse aliasResponse() {
        return GetAliasResponse.of(builder -> builder
                .putResult("library-chunks-v1", IndexAliases.of(index -> index
                        .aliases(OpenSearchProjectionMapping.ALIAS, AliasDefinition.of(alias -> alias))))
                .putResult(OpenSearchProjectionMapping.INDEX, IndexAliases.of(index -> index
                        .aliases(OpenSearchProjectionMapping.ALIAS, AliasDefinition.of(alias -> alias
                                .isWriteIndex(true))))));
    }
}
