
package com.example.rag.doc;

import org.apache.poi.xwpf.usermodel.*;

import java.util.List;

public class DocxExtractor {

    /**
     * Wyciąga tekst z dokumentu DOCX:
     * - paragrafy
     * - tabele (wiersze: komórka1 | komórka2 | ...)
     */
    public static String extractFullText(XWPFDocument doc) {

        StringBuilder sb = new StringBuilder();

        List<IBodyElement> bodyElements = doc.getBodyElements();

        for (IBodyElement bodyElement : bodyElements) {

            if (bodyElement instanceof XWPFParagraph paragraph) {
                appendParagraph(sb, paragraph);

            } else if (bodyElement instanceof XWPFTable table) {
                appendTable(sb, table);
            }
        }

        return sb.toString();
    }

    private static void appendParagraph(
            StringBuilder sb,
            XWPFParagraph paragraph) {

        String text = paragraph.getText();

        if (text != null && !text.isBlank()) {
            sb.append(text).append("\n");
        }
    }

    private static void appendTable(
            StringBuilder sb,
            XWPFTable table) {

        sb.append("[TABELA]\n");

        for (XWPFTableRow row : table.getRows()) {

            StringBuilder rowSb = new StringBuilder();
            boolean firstCell = true;

            for (XWPFTableCell cell : row.getTableCells()) {

                if (!firstCell) {
                    rowSb.append(" | ");
                }

                String cellText = cell.getText();

                if (cellText != null) {
                    cellText = cellText.replace("\n", " ").trim();
                }

                rowSb.append(cellText == null ? "" : cellText);
                firstCell = false;
            }

            String rowText = rowSb.toString().trim();

            if (!rowText.isEmpty()) {
                sb.append(rowText).append("\n");
            }
        }

        sb.append("[KONIEC TABELI]\n\n");
    }
}
