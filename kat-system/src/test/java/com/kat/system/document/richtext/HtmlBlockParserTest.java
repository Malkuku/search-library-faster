package com.kat.system.document.richtext;

import com.kat.system.document.chunk.SourceBlock;
import com.kat.system.ingest.IngestErrorCode;
import com.kat.system.ingest.IngestException;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class HtmlBlockParserTest {

    private final HtmlBlockParser parser = new HtmlBlockParser();

    @Test
    void extractsBlocksAnchorAndHeadingPath() {
        List<SourceBlock> blocks = parser.parse("""
                <article id="intro"><h1>指南</h1><p id="p1">第一段 <strong>内容</strong></p></article>
                """);

        assertThat(blocks).anySatisfy(block -> {
            assertThat(block.text()).isEqualTo("第一段 内容");
            assertThat(block.anchorId()).isEqualTo("p1");
            assertThat(block.structurePath()).containsExactly("指南");
        });
    }

    @Test
    void reportsMarkupWithoutTextAsNoText() {
        assertThatThrownBy(() -> parser.parse("<div><span></span></div>"))
                .isInstanceOfSatisfying(IngestException.class,
                        exception -> assertThat(exception.errorCode())
                                .isEqualTo(IngestErrorCode.RICH_TEXT_NO_TEXT));
    }
}
