package com.kat.system.document.richtext;

import com.kat.system.document.chunk.SourceBlock;
import com.kat.system.ingest.IngestErrorCode;
import com.kat.system.ingest.IngestException;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class MarkdownBlockParserTest {

    private final MarkdownBlockParser parser = new MarkdownBlockParser();

    @Test
    void extractsHeadingPathAndParagraphText() {
        List<SourceBlock> blocks = parser.parse("""
                # 指南

                第一段 **内容**
                """);

        assertThat(blocks).anySatisfy(block -> {
            assertThat(block.text()).isEqualTo("第一段 内容");
            assertThat(block.structurePath()).containsExactly("指南");
        });
    }

    @Test
    void reportsBlankMarkdownAsNoText() {
        assertThatThrownBy(() -> parser.parse("   \n\t"))
                .isInstanceOfSatisfying(IngestException.class,
                        exception -> assertThat(exception.errorCode())
                                .isEqualTo(IngestErrorCode.RICH_TEXT_NO_TEXT));
    }
}
