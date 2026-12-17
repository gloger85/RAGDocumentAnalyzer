
package com.example.rag.chunk;

import java.util.ArrayList;
import java.util.List;
import java.util.logging.Logger;

public class TextChunker {

    // Maksymalna liczba chunków na tekst – zabezpieczenie przed OOM
    private static final int MAX_CHUNKS = 200; // dostosuj według potrzeb

    // Logger do pliku
    private static final Logger LOGGER =
            Logger.getLogger(TextChunker.class.getName());

    public static List<String> chunk(String text, int maxChunkSize, int overlap) {
        List<String> chunks = new ArrayList<>();

        if (text == null || text.isBlank()) {
            return chunks;
        }

        int start = 0;
        int chunkCount = 0;

        while (start < text.length() && chunkCount < MAX_CHUNKS) {
            int end = Math.min(text.length(), start + maxChunkSize);
            String chunk = text.substring(start, end);
            chunks.add(chunk.trim());
            chunkCount++;

            if (end >= text.length()) {
                break;
            }

            start = end - overlap;
            if (start < 0) start = 0;
        }

        if (start < text.length()) {
            LOGGER.warning("[WARN] Tekst był dłuższy niż " + (MAX_CHUNKS * maxChunkSize)
                    + " znaków. Ograniczono do " + MAX_CHUNKS + " chunków.");
        }

        return chunks;
    }
}
