package com.kat.system.ingest;

import org.junit.jupiter.api.Test;

import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

class ProcessingIdentityTest {

    @Test
    void hashesProcessingConfigAndLengthPrefixedVersionIdentityDeterministically() {
        UUID documentId = UUID.fromString("018f0f0c-6f8d-7c45-a878-1c62c19c0001");
        String sourceHash = ProcessingIdentity.sha256("pdf-content".getBytes());

        String first = ProcessingIdentity.versionFingerprint(documentId, sourceHash);
        String second = ProcessingIdentity.versionFingerprint(documentId, sourceHash);

        assertThat(ProcessingIdentity.PROCESSING_CONFIG_HASH).hasSize(64);
        assertThat(first).hasSize(64).isEqualTo(second);
        assertThat(ProcessingIdentity.versionFingerprint(UUID.randomUUID(), sourceHash)).isNotEqualTo(first);
        assertThat(ProcessingIdentity.versionFingerprint(documentId,
                ProcessingIdentity.sha256("other-content".getBytes()))).isNotEqualTo(first);
    }
}
