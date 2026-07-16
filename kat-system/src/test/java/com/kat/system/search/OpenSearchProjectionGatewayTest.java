package com.kat.system.search;

import com.kat.system.ingest.IngestErrorCode;
import com.kat.system.ingest.IngestException;
import org.junit.jupiter.api.Test;
import org.opensearch.client.opensearch.OpenSearchClient;
import org.opensearch.client.opensearch.core.UpdateByQueryRequest;
import org.opensearch.client.opensearch.core.UpdateByQueryResponse;

import java.io.IOException;
import java.util.Collections;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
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

    private UpdateByQueryResponse response(long updated, long versionConflicts) {
        return UpdateByQueryResponse.of(builder -> builder
                .updated(updated)
                .versionConflicts(versionConflicts)
                .failures(Collections.emptyList()));
    }
}
