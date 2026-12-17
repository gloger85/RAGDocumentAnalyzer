
package com.example.rag.doc;

import org.apache.poi.xwpf.usermodel.XWPFDocument;

import java.io.FileInputStream;
import java.io.IOException;
import java.util.ArrayList;
import java.util.List;

public class DocxReader {

    public static String extractText(String filePath) throws IOException {
        try (FileInputStream fis = new FileInputStream(filePath);
             XWPFDocument doc = new XWPFDocument(fis)) {

            // Nowa logika: używamy DocxExtractor, który obsługuje paragrafy + tabele
            return DocxExtractor.extractFullText(doc);
        }
    }

    public static List<String> extractParagraphs(String filePath) throws IOException {
        try (FileInputStream fis = new FileInputStream(filePath);
             XWPFDocument document = new XWPFDocument(fis)) {

            List<String> paragraphs = new ArrayList<>();
            document.getParagraphs().forEach(p -> {
                String text = p.getText();
                if (text != null && !text.isBlank()) {
                    paragraphs.add(text);
                }
            });

            return paragraphs;
        }
    }
}
