package com.kat.system.document.chunk;

import dev.langchain4j.data.document.Document;
import dev.langchain4j.data.document.DocumentSplitter;
import dev.langchain4j.data.document.splitter.DocumentSplitters;
import dev.langchain4j.data.segment.TextSegment;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.UUID;

public final class DocumentChunker {

    public static final int MAX_CHUNK_CHARS = 800;
    public static final int OVERLAP_CHARS = 100;

    private final TextNormalizer normalizer;
    private final DocumentSplitter splitter;

    public DocumentChunker() {
        this(new TextNormalizer(), DocumentSplitters.recursive(MAX_CHUNK_CHARS, OVERLAP_CHARS));
    }

    DocumentChunker(TextNormalizer normalizer, DocumentSplitter splitter) {
        this.normalizer = Objects.requireNonNull(normalizer, "normalizer must not be null");
        this.splitter = Objects.requireNonNull(splitter, "splitter must not be null");
    }

    public ChunkingResult chunk(UUID documentVersionId, List<PageText> pages) {
        return chunkBlocks(documentVersionId, pages.stream().map(PageText::toSourceBlock).toList());
    }

    public ChunkingResult chunkBlocks(UUID documentVersionId, List<SourceBlock> blocks) {
        Objects.requireNonNull(documentVersionId, "documentVersionId must not be null");
        Objects.requireNonNull(blocks, "blocks must not be null");

        StringBuilder extractedText = new StringBuilder();
        List<PendingChunk> pendingChunks = new ArrayList<>();
        for (int blockIndex = 0; blockIndex < blocks.size(); blockIndex++) {
            SourceBlock block = Objects.requireNonNull(blocks.get(blockIndex), "block must not be null");
            if (blockIndex > 0) {
                extractedText.append('\n');
            }
            int blockStartOffset = extractedText.length();
            String normalizedBlock = normalizer.normalize(block.text());
            extractedText.append(normalizedBlock);
            pendingChunks.addAll(splitBlock(block, normalizedBlock, blockStartOffset));
        }

        String snapshot = extractedText.toString();
        List<ContentChunkDraft> chunks = new ArrayList<>(pendingChunks.size());
        for (PendingChunk pending : pendingChunks) {
            String content = snapshot.substring(pending.startOffset(), pending.endOffset());
            if (!content.isBlank()) {
                chunks.add(new ContentChunkDraft(
                        ContentChunkIds.forVersionOrdinal(documentVersionId, chunks.size()),
                        documentVersionId,
                        content,
                        chunks.size(),
                        pending.startOffset(),
                        pending.endOffset(),
                        pending.pageNumber(),
                        pending.anchorId(),
                        pending.structurePath()
                ));
            }
        }
        return new ChunkingResult(snapshot, chunks);
    }

    private List<PendingChunk> splitBlock(SourceBlock block, String normalizedBlock, int blockStartOffset) {
        if (normalizedBlock.isBlank()) {
            return List.of();
        }

        List<TextSegment> segments = splitter.split(Document.from(normalizedBlock));
        CanonicalText source = CanonicalText.from(normalizedBlock);
        List<PendingChunk> chunks = new ArrayList<>(segments.size());
        int previousCanonicalStart = -1;
        int previousCanonicalEnd = -1;

        for (TextSegment segment : segments) {
            String candidate = CanonicalText.canonicalize(segment.text());
            if (candidate.isBlank()) {
                continue;
            }
            int minimumStart = previousCanonicalStart < 0 ? 0 : previousCanonicalStart + 1;
            int expectedStart = previousCanonicalStart < 0
                    ? 0
                    : Math.max(minimumStart, previousCanonicalEnd - OVERLAP_CHARS);
            int canonicalStart = source.findNearest(candidate, minimumStart, expectedStart);
            int canonicalEnd = canonicalStart + candidate.length();
            int localStart = source.originalStart(canonicalStart);
            int localEnd = source.originalEnd(canonicalEnd - 1);
            chunks.add(new PendingChunk(
                    blockStartOffset + localStart,
                    blockStartOffset + localEnd,
                    block.pageNumber(),
                    block.anchorId(),
                    block.structurePath()
            ));
            previousCanonicalStart = canonicalStart;
            previousCanonicalEnd = canonicalEnd;
        }
        return chunks;
    }

    private record PendingChunk(int startOffset, int endOffset, Integer pageNumber, String anchorId,
                                List<String> structurePath) {
    }

    private record CanonicalText(String text, int[] originalStarts, int[] originalEnds) {

        static CanonicalText from(String source) {
            StringBuilder canonical = new StringBuilder(source.length());
            List<Integer> starts = new ArrayList<>(source.length());
            List<Integer> ends = new ArrayList<>(source.length());
            for (int index = 0; index < source.length(); ) {
                int codePoint = source.codePointAt(index);
                int next = index + Character.charCount(codePoint);
                if (isWhitespace(codePoint)) {
                    int whitespaceStart = index;
                    int whitespaceEnd = next;
                    while (whitespaceEnd < source.length()) {
                        int following = source.codePointAt(whitespaceEnd);
                        if (!isWhitespace(following)) {
                            break;
                        }
                        whitespaceEnd += Character.charCount(following);
                    }
                    canonical.append(' ');
                    starts.add(whitespaceStart);
                    ends.add(whitespaceEnd);
                    index = whitespaceEnd;
                } else {
                    canonical.appendCodePoint(codePoint);
                    for (int charIndex = index; charIndex < next; charIndex++) {
                        starts.add(index);
                        ends.add(next);
                    }
                    index = next;
                }
            }
            return new CanonicalText(
                    canonical.toString(),
                    starts.stream().mapToInt(Integer::intValue).toArray(),
                    ends.stream().mapToInt(Integer::intValue).toArray()
            );
        }

        static String canonicalize(String value) {
            return from(value).text();
        }

        int findNearest(String candidate, int minimumStart, int expectedStart) {
            int nearest = -1;
            int nearestDistance = Integer.MAX_VALUE;
            for (int found = text.indexOf(candidate, minimumStart);
                 found >= 0;
                 found = text.indexOf(candidate, found + 1)) {
                int distance = Math.abs(found - expectedStart);
                if (distance < nearestDistance) {
                    nearest = found;
                    nearestDistance = distance;
                }
                if (found > expectedStart && distance > nearestDistance) {
                    break;
                }
            }
            if (nearest < 0) {
                throw new IllegalStateException("Splitter output cannot be mapped to the normalized page text");
            }
            return nearest;
        }

        int originalStart(int canonicalIndex) {
            return originalStarts[canonicalIndex];
        }

        int originalEnd(int canonicalIndex) {
            return originalEnds[canonicalIndex];
        }

        private static boolean isWhitespace(int codePoint) {
            return Character.isWhitespace(codePoint) || Character.isSpaceChar(codePoint);
        }
    }
}
