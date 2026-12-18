
package com.smartopd.system.service;

import org.apache.pdfbox.Loader;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.text.PDFTextStripper;
import org.springframework.stereotype.Service;

import java.io.IOException;
import java.io.InputStream;

@Service
public class PdfTextExtractionService {

    public String extractText(InputStream inputStream)
            throws IOException {

        if (inputStream == null) {
            throw new IllegalArgumentException(
                    "PDF file is required."
            );
        }

        byte[] pdfBytes = inputStream.readAllBytes();

        if (pdfBytes.length == 0) {
            throw new IllegalArgumentException(
                    "PDF file is empty."
            );
        }

        try (PDDocument document = Loader.loadPDF(pdfBytes)) {

            if (document.isEncrypted()) {
                throw new IllegalArgumentException(
                        "Encrypted PDFs are not supported."
                );
            }

            PDFTextStripper stripper = new PDFTextStripper();

            String extractedText = stripper.getText(document);

            if (extractedText == null || extractedText.isBlank()) {
                throw new IllegalStateException(
                        "No readable text found. This PDF may be scanned "
                                + "and require OCR."
                );
            }

            return extractedText.trim();
        }
    }
}
