package com.kat.system.document.chunk;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class TextNormalizerTest {

    private final TextNormalizer normalizer = new TextNormalizer();

    @Test
    void normalizesUnicodeLineEndingsControlsAndHorizontalWhitespace() {
        String decomposedAccent = "e\u0301";
        String input = "甲\t  乙\r\n" + decomposedAccent + "\r丙\u0000\u0007丁\n\n尾";

        String normalized = normalizer.normalize(input);

        assertThat(normalized).isEqualTo("甲 乙\né\n丙丁\n\n尾");
    }

    @Test
    void preservesCasePunctuationAndLineBoundaries() {
        assertThat(normalizer.normalize("ABC，中国！\n第二段？"))
                .isEqualTo("ABC，中国！\n第二段？");
    }
}
