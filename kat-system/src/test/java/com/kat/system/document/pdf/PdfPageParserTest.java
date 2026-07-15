package com.kat.system.document.pdf;

import com.kat.system.document.chunk.PageText;
import com.kat.system.ingest.IngestErrorCode;
import com.kat.system.ingest.IngestException;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.pdmodel.PDPage;
import org.apache.pdfbox.pdmodel.PDPageContentStream;
import org.apache.pdfbox.pdmodel.font.PDType1Font;
import org.apache.pdfbox.pdmodel.font.Standard14Fonts;
import org.junit.jupiter.api.Test;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class PdfPageParserTest {

    private final PdfPageParser parser = new PdfPageParser();

    @Test
    void extractsEachPdfPageSeparately() throws Exception {
        byte[] pdf = pdfWithPages("first-page-marker", "second-page-marker");

        List<PageText> pages = parser.parse(new ByteArrayInputStream(pdf));

        assertThat(pages).extracting(PageText::pageNumber).containsExactly(1, 2);
        assertThat(pages.get(0).text()).contains("first-page-marker").doesNotContain("second-page-marker");
        assertThat(pages.get(1).text()).contains("second-page-marker").doesNotContain("first-page-marker");
    }

    @Test
    void rejectsPdfWithoutExtractableText() throws Exception {
        byte[] pdf;
        try (PDDocument document = new PDDocument(); ByteArrayOutputStream output = new ByteArrayOutputStream()) {
            document.addPage(new PDPage());
            document.save(output);
            pdf = output.toByteArray();
        }

        assertThatThrownBy(() -> parser.parse(new ByteArrayInputStream(pdf)))
                .isInstanceOfSatisfying(IngestException.class,
                        exception -> assertThat(exception.errorCode()).isEqualTo(IngestErrorCode.PDF_NO_TEXT));
    }

    private byte[] pdfWithPages(String... texts) throws Exception {
        try (PDDocument document = new PDDocument(); ByteArrayOutputStream output = new ByteArrayOutputStream()) {
            PDType1Font font = new PDType1Font(Standard14Fonts.FontName.HELVETICA);
            for (String text : texts) {
                PDPage page = new PDPage();
                document.addPage(page);
                try (PDPageContentStream content = new PDPageContentStream(document, page)) {
                    content.beginText();
                    content.setFont(font, 12);
                    content.newLineAtOffset(72, 720);
                    content.showText(text);
                    content.endText();
                }
            }
            document.save(output);
            return output.toByteArray();
        }
    }
}
