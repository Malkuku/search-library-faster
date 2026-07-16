package com.kat.system.search;

import org.junit.jupiter.api.Test;
import org.opensearch.client.opensearch._types.mapping.DynamicMapping;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

class OpenSearchProjectionMappingTest {

    @Test
    void definesProductionVersionedSingleShardIcuAndCjkProjection() {
        var settings = OpenSearchProjectionMapping.settings();
        var mappings = OpenSearchProjectionMapping.mappings();
        var analyzer = settings.analysis().analyzer().get("library_icu").custom();
        var content = mappings.properties().get("content").text();
        var title = mappings.properties().get("title").text();

        assertThat(OpenSearchProjectionMapping.INDEX).isEqualTo("library-chunks-v2");
        assertThat(OpenSearchProjectionMapping.ALIAS).isEqualTo("library-chunks");
        assertThat(settings.numberOfShards()).isEqualTo(1);
        assertThat(settings.numberOfReplicas()).isZero();
        assertThat(analyzer.tokenizer()).isEqualTo("icu_tokenizer");
        assertThat(analyzer.filter()).isEqualTo(List.of("cjk_width", "lowercase"));
        assertThat(mappings.dynamic()).isEqualTo(DynamicMapping.Strict);
        assertThat(content.analyzer()).isEqualTo("library_icu");
        assertThat(content.fields().get("cjk").text().analyzer()).isEqualTo("cjk");
        assertThat(title.fields().get("cjk").text().analyzer()).isEqualTo("cjk");
        assertThat(mappings.properties().get("anchorId").isKeyword()).isTrue();
        assertThat(mappings.properties().get("structurePath").text().analyzer()).isEqualTo("library_icu");
        assertThat(mappings.properties().get("isPublished").isBoolean()).isTrue();
    }
}
