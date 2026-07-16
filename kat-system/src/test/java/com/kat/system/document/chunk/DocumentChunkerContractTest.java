package com.kat.system.document.chunk;

import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.UUID;
import java.util.stream.IntStream;

import static org.assertj.core.api.Assertions.assertThat;

class DocumentChunkerContractTest {

    private static final UUID VERSION_ID = UUID.fromString("018f0f0c-6f8d-7c45-a878-1c62c19c0001");

    private final DocumentChunker chunker = new DocumentChunker();

    @Test
    void usesStableUuidV5IdentityAlgorithm() {
        assertThat(ContentChunkIds.forVersionOrdinal(VERSION_ID, 0))
                .isEqualTo(UUID.fromString("defc6562-9d94-5ace-8c0f-7e0a27c0a812"));
    }

    @Test
    void producesDeterministicOrderOffsetsAndVersionScopedIds() {
        List<PageText> pages = List.of(
                new PageText(1, paragraphs("第一页，中文标点有效。", 80)),
                new PageText(2, paragraphs("第二页，仍然稳定！", 80))
        );

        ChunkingResult first = chunker.chunk(VERSION_ID, pages);
        ChunkingResult second = chunker.chunk(VERSION_ID, pages);

        assertThat(first).isEqualTo(second);
        assertThat(first.chunks()).isNotEmpty();
        assertThat(first.chunks()).extracting(ContentChunkDraft::ordinal)
                .containsExactlyElementsOf(IntStream.range(0, first.chunks().size()).boxed().toList());
        assertThat(first.chunks()).allSatisfy(chunk -> {
            assertThat(chunk.contentChunkId().version()).isEqualTo(5);
            assertThat(chunk.documentVersionId()).isEqualTo(VERSION_ID);
            assertThat(chunk.content()).isNotBlank();
            assertThat(chunk.content()).isEqualTo(
                    first.extractedText().substring(chunk.startOffset(), chunk.endOffset()));
        });

        ChunkingResult otherVersion = chunker.chunk(UUID.randomUUID(), pages);
        assertThat(otherVersion.chunks()).extracting(ContentChunkDraft::contentChunkId)
                .doesNotContainAnyElementsOf(first.chunks().stream()
                        .map(ContentChunkDraft::contentChunkId)
                        .toList());
    }

    @Test
    void returnsNoChunksForEmptyOrControlOnlyPages() {
        ChunkingResult result = chunker.chunk(VERSION_ID, List.of(
                new PageText(1, ""),
                new PageText(2, "\u0000\u0007")
        ));

        assertThat(result.chunks()).isEmpty();
        assertThat(result.extractedText()).isEqualTo("\n");
    }

    @Test
    void neverCrossesPdfPageBoundariesAndKeepsGlobalOrdinals() {
        String pageOneMarker = "第一页唯一词天青石";
        String pageTwoMarker = "第二页唯一词孔雀蓝";
        ChunkingResult result = chunker.chunk(VERSION_ID, List.of(
                new PageText(7, paragraphs(pageOneMarker, 100)),
                new PageText(9, paragraphs(pageTwoMarker, 100))
        ));

        assertThat(result.chunks()).anySatisfy(chunk -> {
            assertThat(chunk.pageNumber()).isEqualTo(7);
            assertThat(chunk.content()).contains(pageOneMarker).doesNotContain(pageTwoMarker);
        });
        assertThat(result.chunks()).anySatisfy(chunk -> {
            assertThat(chunk.pageNumber()).isEqualTo(9);
            assertThat(chunk.content()).contains(pageTwoMarker).doesNotContain(pageOneMarker);
        });
        assertThat(result.chunks()).extracting(ContentChunkDraft::ordinal)
                .containsExactlyElementsOf(IntStream.range(0, result.chunks().size()).boxed().toList());
    }

    @Test
    void appliesEightHundredCharacterLimitAndOneHundredCharacterOverlap() {
        String unbreakable = uniqueText(1_900);

        ChunkingResult result = chunker.chunk(VERSION_ID, List.of(new PageText(1, unbreakable)));

        assertThat(result.chunks()).hasSizeGreaterThan(1).allSatisfy(chunk -> {
            assertThat(chunk.content().length()).isLessThanOrEqualTo(DocumentChunker.MAX_CHUNK_CHARS);
            assertThat(chunk.content()).isEqualTo(
                    result.extractedText().substring(chunk.startOffset(), chunk.endOffset()));
        });
        for (int index = 1; index < result.chunks().size(); index++) {
            ContentChunkDraft previous = result.chunks().get(index - 1);
            ContentChunkDraft current = result.chunks().get(index);
            assertThat(previous.endOffset() - current.startOffset())
                    .isEqualTo(DocumentChunker.OVERLAP_CHARS);
        }
    }

    @Test
    void handlesChinesePunctuationLongParagraphsAndDenseWhitespaceAsRealSubstrings() {
        String page = "  第一章：检索。\t\t这里有中文逗号，句号。\n\n\n"
                + paragraphs("这是一个没有短句边界的长段落", 180)
                + "\n\n  末尾！  ";

        ChunkingResult result = chunker.chunk(VERSION_ID, List.of(new PageText(3, page)));

        assertThat(result.extractedText()).doesNotContain("\t").contains("第一章：检索。", "\n\n\n");
        assertThat(result.chunks()).isNotEmpty().allSatisfy(chunk -> {
            assertThat(chunk.pageNumber()).isEqualTo(3);
            assertThat(chunk.content()).isNotBlank();
            assertThat(chunk.content()).isEqualTo(
                    result.extractedText().substring(chunk.startOffset(), chunk.endOffset()));
        });
    }

    @Test
    void advancesOffsetsWhenIdenticalParagraphsRepeat() {
        String repeatedPage = String.join("\n\n", IntStream.range(0, 180)
                .mapToObj(index -> "完全相同的重复段落用于验证候选位置映射。")
                .toList());

        ChunkingResult result = chunker.chunk(VERSION_ID, List.of(new PageText(1, repeatedPage)));

        assertThat(result.chunks()).hasSizeGreaterThan(2).allSatisfy(chunk ->
                assertThat(chunk.content()).isEqualTo(
                        result.extractedText().substring(chunk.startOffset(), chunk.endOffset())));
        for (int index = 1; index < result.chunks().size(); index++) {
            assertThat(result.chunks().get(index).startOffset())
                    .isGreaterThan(result.chunks().get(index - 1).startOffset());
        }
    }

    @Test
    void preservesAnchorAndMultilevelStructurePathFromSourceBlocks() {
        ChunkingResult result = chunker.chunkBlocks(VERSION_ID, List.of(
                SourceBlock.located("安装章节正文", "install", List.of("指南", "安装")),
                SourceBlock.located("配置章节正文", null, List.of("指南", "配置"))
        ));

        assertThat(result.chunks()).hasSize(2);
        assertThat(result.chunks().get(0).anchorId()).isEqualTo("install");
        assertThat(result.chunks().get(0).structurePath()).containsExactly("指南", "安装");
        assertThat(result.chunks().get(1).anchorId()).isNull();
        assertThat(result.chunks().get(1).structurePath()).containsExactly("指南", "配置");
        assertThat(result.chunks()).allSatisfy(chunk ->
                assertThat(chunk.content()).isEqualTo(
                        result.extractedText().substring(chunk.startOffset(), chunk.endOffset())));
    }

    private static String paragraphs(String sentence, int repetitions) {
        return String.join("\n\n", IntStream.range(0, repetitions)
                .mapToObj(index -> sentence + index)
                .toList());
    }

    private static String uniqueText(int length) {
        String alphabet = "甲乙丙丁戊己庚辛壬癸0123456789";
        StringBuilder text = new StringBuilder(length);
        for (int index = 0; index < length; index++) {
            text.append(alphabet.charAt(index % alphabet.length()));
        }
        return text.toString();
    }
}
