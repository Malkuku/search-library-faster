package com.kat.system.document.richtext;

import com.kat.system.document.chunk.SourceBlock;
import com.kat.system.ingest.IngestErrorCode;
import com.kat.system.ingest.IngestException;
import com.vladsch.flexmark.ast.Heading;
import com.vladsch.flexmark.ast.Paragraph;
import com.vladsch.flexmark.ast.ThematicBreak;
import com.vladsch.flexmark.parser.Parser;
import com.vladsch.flexmark.util.ast.Node;
import com.vladsch.flexmark.util.ast.TextCollectingVisitor;

import java.util.ArrayList;
import java.util.List;

public class MarkdownBlockParser {

    private final Parser parser = Parser.builder().build();
    private final TextCollectingVisitor textCollector = new TextCollectingVisitor();

    public List<SourceBlock> parse(String markdown) {
        try {
            Node document = parser.parse(markdown);
            List<SourceBlock> blocks = new ArrayList<>();
            collect(document, blocks, new ArrayList<>());
            if (blocks.stream().noneMatch(block -> !block.text().isBlank())) {
                throw new IngestException(IngestErrorCode.RICH_TEXT_NO_TEXT,
                        "Markdown contains no extractable text");
            }
            return List.copyOf(blocks);
        } catch (IngestException exception) {
            throw exception;
        } catch (RuntimeException exception) {
            throw new IngestException(IngestErrorCode.RICH_TEXT_PARSE_FAILED,
                    "Failed to parse Markdown", exception);
        }
    }

    private void collect(Node node, List<SourceBlock> blocks, List<String> structurePath) {
        for (Node child = node.getFirstChild(); child != null; child = child.getNext()) {
            if (child instanceof Heading heading) {
                String text = textCollector.collectAndGetText(heading);
                if (!text.isBlank()) {
                    updateStructurePath(structurePath, heading.getLevel(), text.strip());
                    blocks.add(SourceBlock.located(text, null, structurePath));
                }
            } else if (child instanceof Paragraph) {
                String text = textCollector.collectAndGetText(child);
                if (!text.isBlank()) {
                    blocks.add(SourceBlock.located(text, null, structurePath));
                }
            } else if (!(child instanceof ThematicBreak)) {
                collect(child, blocks, new ArrayList<>(structurePath));
            }
        }
    }

    private void updateStructurePath(List<String> structurePath, int headingLevel, String heading) {
        while (structurePath.size() >= headingLevel) {
            structurePath.removeLast();
        }
        structurePath.add(heading);
    }
}
