package com.kat.system.document.docx;

import com.kat.system.document.chunk.SourceBlock;
import com.kat.system.ingest.IngestErrorCode;
import com.kat.system.ingest.IngestException;
import org.apache.poi.xwpf.usermodel.XWPFDocument;
import org.apache.poi.xwpf.usermodel.XWPFParagraph;
import org.apache.poi.xwpf.usermodel.XWPFTable;
import org.junit.jupiter.api.Test;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class DocxBlockParserTest {

    private final DocxBlockParser parser = new DocxBlockParser();

    @Test
    void extractsHeadingParagraphAndTableBlocksWithStructurePath() throws Exception {
        byte[] docx = docxWithContent();

        List<SourceBlock> blocks = parser.parse(new ByteArrayInputStream(docx));

        assertThat(blocks).extracting(SourceBlock::text)
                .anySatisfy(text -> assertThat(text).contains("第一章"))
                .anySatisfy(text -> assertThat(text).contains("正文段落"))
                .anySatisfy(text -> assertThat(text).contains("单元格A", "单元格B"));
        assertThat(blocks).allSatisfy(block -> assertThat(block.structurePath()).contains("第一章"));
    }

    @Test
    void reportsCorruptDocxAsParseFailure() {
        assertThatThrownBy(() -> parser.parse(new ByteArrayInputStream("not-docx".getBytes())))
                .isInstanceOfSatisfying(IngestException.class,
                        exception -> assertThat(exception.errorCode()).isEqualTo(IngestErrorCode.DOCX_PARSE_FAILED));
    }

    @Test
    void reportsDocxWithoutTextAsNoText() throws Exception {
        try (XWPFDocument document = new XWPFDocument();
             ByteArrayOutputStream output = new ByteArrayOutputStream()) {
            document.createParagraph();
            document.write(output);

            assertThatThrownBy(() -> parser.parse(new ByteArrayInputStream(output.toByteArray())))
                    .isInstanceOfSatisfying(IngestException.class,
                            exception -> assertThat(exception.errorCode()).isEqualTo(IngestErrorCode.DOCX_NO_TEXT));
        }
    }

    private byte[] docxWithContent() throws Exception {
        try (XWPFDocument document = new XWPFDocument();
             ByteArrayOutputStream output = new ByteArrayOutputStream()) {
            XWPFParagraph heading = document.createParagraph();
            heading.setStyle("Heading1");
            heading.createRun().setText("第一章");
            document.createParagraph().createRun().setText("正文段落");
            XWPFTable table = document.createTable(1, 2);
            table.getRow(0).getCell(0).setText("单元格A");
            table.getRow(0).getCell(1).setText("单元格B");
            document.write(output);
            return output.toByteArray();
        }
    }
}
