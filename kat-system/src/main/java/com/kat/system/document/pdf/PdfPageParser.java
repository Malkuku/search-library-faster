package com.kat.system.document.pdf;

import com.kat.system.document.chunk.PageText;
import com.kat.system.ingest.IngestErrorCode;
import com.kat.system.ingest.IngestException;
import org.apache.pdfbox.Loader;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.text.PDFTextStripper;

import java.io.IOException;
import java.io.InputStream;
import java.util.ArrayList;
import java.util.List;

public class PdfPageParser {

    public List<PageText> parse(InputStream input) {
        try (PDDocument document = Loader.loadPDF(input.readAllBytes())) {
            PDFTextStripper stripper = new PDFTextStripper();
            List<PageText> pages = new ArrayList<>(document.getNumberOfPages());
            boolean hasText = false;
            for (int pageNumber = 1; pageNumber <= document.getNumberOfPages(); pageNumber++) {
                stripper.setStartPage(pageNumber);
                stripper.setEndPage(pageNumber);
                String text = stripper.getText(document);
                pages.add(new PageText(pageNumber, text));
                hasText |= !text.isBlank();
            }
            if (!hasText) {
                throw new IngestException(
                        IngestErrorCode.PDF_NO_TEXT,
                        "PDF contains no extractable text; scanned PDFs require OCR and are not supported"
                );
            }
            return List.copyOf(pages);
        } catch (IngestException exception) {
            throw exception;
        } catch (IOException | RuntimeException exception) {
            throw new IngestException(IngestErrorCode.PDF_PARSE_FAILED, "Failed to parse PDF", exception);
        }
    }
}
