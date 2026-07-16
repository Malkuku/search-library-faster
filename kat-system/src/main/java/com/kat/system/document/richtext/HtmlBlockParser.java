package com.kat.system.document.richtext;

import com.kat.system.document.chunk.SourceBlock;
import com.kat.system.ingest.IngestErrorCode;
import com.kat.system.ingest.IngestException;
import org.jsoup.Jsoup;
import org.jsoup.nodes.Document;
import org.jsoup.nodes.Element;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Set;

public class HtmlBlockParser {

    private static final Set<String> BLOCK_TAGS = Set.of(
            "address", "article", "aside", "blockquote", "dd", "div", "dt", "figcaption",
            "footer", "li", "main", "p", "pre", "section", "td", "th");

    public List<SourceBlock> parse(String html) {
        try {
            Document document = Jsoup.parse(html);
            List<SourceBlock> blocks = new ArrayList<>();
            traverse(document.body(), blocks, new ArrayList<>(), null);
            if (blocks.stream().noneMatch(block -> !block.text().isBlank())) {
                throw new IngestException(IngestErrorCode.RICH_TEXT_NO_TEXT,
                        "HTML contains no extractable text");
            }
            return List.copyOf(blocks);
        } catch (IngestException exception) {
            throw exception;
        } catch (RuntimeException exception) {
            throw new IngestException(IngestErrorCode.RICH_TEXT_PARSE_FAILED,
                    "Failed to parse HTML", exception);
        }
    }

    private void traverse(Element element, List<SourceBlock> blocks, List<String> structurePath, String inheritedAnchor) {
        String anchor = element.id().isBlank() ? inheritedAnchor : element.id();
        String tag = element.tagName().toLowerCase(Locale.ROOT);
        Integer headingLevel = headingLevel(tag);
        if (headingLevel != null) {
            String text = element.text();
            if (!text.isBlank()) {
                updateStructurePath(structurePath, headingLevel, text.strip());
                blocks.add(SourceBlock.located(text, anchor, structurePath));
            }
            return;
        }
        if (BLOCK_TAGS.contains(tag) && hasNoBlockChildren(element)) {
            String text = element.text();
            if (!text.isBlank()) {
                blocks.add(SourceBlock.located(text, anchor, structurePath));
            }
            return;
        }
        for (Element child : element.children()) {
            traverse(child, blocks, structurePath, anchor);
        }
    }

    private boolean hasNoBlockChildren(Element element) {
        return element.children().stream()
                .map(child -> child.tagName().toLowerCase(Locale.ROOT))
                .noneMatch(tag -> BLOCK_TAGS.contains(tag) || headingLevel(tag) != null);
    }

    private Integer headingLevel(String tag) {
        if (tag.length() == 2 && tag.charAt(0) == 'h' && Character.isDigit(tag.charAt(1))) {
            int level = tag.charAt(1) - '0';
            if (level >= 1 && level <= 6) {
                return level;
            }
        }
        return null;
    }

    private void updateStructurePath(List<String> structurePath, int headingLevel, String heading) {
        while (structurePath.size() >= headingLevel) {
            structurePath.removeLast();
        }
        structurePath.add(heading);
    }
}
