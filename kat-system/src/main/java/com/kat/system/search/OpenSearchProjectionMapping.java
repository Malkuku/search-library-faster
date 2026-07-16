package com.kat.system.search;

import org.opensearch.client.opensearch._types.mapping.DynamicMapping;
import org.opensearch.client.opensearch._types.mapping.TypeMapping;
import org.opensearch.client.opensearch.indices.IndexSettings;

public final class OpenSearchProjectionMapping {

    public static final String INDEX = "library-chunks-v2";
    public static final String ALIAS = "library-chunks";

    private OpenSearchProjectionMapping() {
    }

    public static IndexSettings settings() {
        return IndexSettings.of(settings -> settings
                .numberOfShards(1)
                .numberOfReplicas(0)
                .analysis(analysis -> analysis.analyzer("library_icu", analyzer -> analyzer
                        .custom(custom -> custom
                                .tokenizer("icu_tokenizer")
                                .filter("cjk_width", "lowercase")))));
    }

    public static TypeMapping mappings() {
        return TypeMapping.of(mapping -> mapping
                .dynamic(DynamicMapping.Strict)
                .properties("contentChunkId", property -> property.keyword(keyword -> keyword))
                .properties("documentId", property -> property.keyword(keyword -> keyword))
                .properties("documentVersionId", property -> property.keyword(keyword -> keyword))
                .properties("title", property -> property.text(text -> text
                        .analyzer("library_icu")
                        .fields("cjk", field -> field.text(cjk -> cjk.analyzer("cjk")))))
                .properties("tags", property -> property.text(text -> text.analyzer("library_icu")))
                .properties("sourceType", property -> property.keyword(keyword -> keyword))
                .properties("content", property -> property.text(text -> text
                        .analyzer("library_icu")
                        .fields("cjk", field -> field.text(cjk -> cjk.analyzer("cjk")))))
                .properties("ordinal", property -> property.integer(integer -> integer))
                .properties("pageNumber", property -> property.integer(integer -> integer))
                .properties("anchorId", property -> property.keyword(keyword -> keyword))
                .properties("structurePath", property -> property.text(text -> text.analyzer("library_icu")))
                .properties("isPublished", property -> property.boolean_(bool -> bool)));
    }
}
