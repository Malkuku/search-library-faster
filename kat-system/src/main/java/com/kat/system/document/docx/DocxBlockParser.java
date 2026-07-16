package com.kat.system.document.docx;

import com.kat.system.document.chunk.SourceBlock;
import com.kat.system.ingest.IngestErrorCode;
import com.kat.system.ingest.IngestException;
import org.apache.poi.openxml4j.exceptions.OLE2NotOfficeXmlFileException;
import org.apache.poi.xwpf.usermodel.IBodyElement;
import org.apache.poi.xwpf.usermodel.XWPFDocument;
import org.apache.poi.xwpf.usermodel.XWPFParagraph;
import org.apache.poi.xwpf.usermodel.XWPFTable;
import org.apache.poi.xwpf.usermodel.XWPFTableCell;
import org.apache.poi.xwpf.usermodel.XWPFTableRow;

import java.io.IOException;
import java.io.InputStream;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

public class DocxBlockParser {

    public List<SourceBlock> parse(InputStream input) {
        try (XWPFDocument document = new XWPFDocument(input)) {
            List<SourceBlock> blocks = new ArrayList<>();
            List<String> structurePath = new ArrayList<>();
            for (IBodyElement element : document.getBodyElements()) {
                if (element instanceof XWPFParagraph paragraph) {
                    appendParagraph(blocks, structurePath, paragraph);
                } else if (element instanceof XWPFTable table) {
                    appendTable(blocks, structurePath, table);
                }
            }
            if (blocks.stream().noneMatch(block -> !block.text().isBlank())) {
                throw new IngestException(IngestErrorCode.DOCX_NO_TEXT,
                        "DOCX contains no extractable text");
            }
            return List.copyOf(blocks);
        } catch (IngestException exception) {
            throw exception;
        } catch (OLE2NotOfficeXmlFileException exception) {
            throw new IngestException(IngestErrorCode.DOCX_PARSE_FAILED,
                    "DOCX is not a valid Office Open XML document", exception);
        } catch (IOException | RuntimeException exception) {
            throw new IngestException(IngestErrorCode.DOCX_PARSE_FAILED,
                    "Failed to parse DOCX", exception);
        }
    }

    private void appendParagraph(List<SourceBlock> blocks, List<String> structurePath, XWPFParagraph paragraph) {
        String text = paragraph.getText();
        if (text == null || text.isBlank()) {
            return;
        }
        Integer headingLevel = headingLevel(paragraph);
        if (headingLevel != null) {
            updateStructurePath(structurePath, headingLevel, text.strip());
        }
        blocks.add(SourceBlock.located(text, null, structurePath));
    }

    private void appendTable(List<SourceBlock> blocks, List<String> structurePath, XWPFTable table) {
        for (XWPFTableRow row : table.getRows()) {
            List<String> cells = new ArrayList<>();
            for (XWPFTableCell cell : row.getTableCells()) {
                String text = cell.getText();
                if (text != null && !text.isBlank()) {
                    cells.add(text.strip());
                }
            }
            if (!cells.isEmpty()) {
                blocks.add(SourceBlock.located(String.join("\t", cells), null, structurePath));
            }
        }
    }

    private Integer headingLevel(XWPFParagraph paragraph) {
        String style = paragraph.getStyle();
        if (style == null || style.isBlank()) {
            return null;
        }
        String normalized = style.toLowerCase(Locale.ROOT).replace(" ", "");
        if (!normalized.startsWith("heading")) {
            return null;
        }
        String digits = normalized.substring("heading".length()).replaceAll("[^0-9]", "");
        if (digits.isBlank()) {
            return 1;
        }
        return Math.max(1, Math.min(6, Integer.parseInt(digits)));
    }

    private void updateStructurePath(List<String> structurePath, int headingLevel, String heading) {
        while (structurePath.size() >= headingLevel) {
            structurePath.removeLast();
        }
        structurePath.add(heading);
    }
}
