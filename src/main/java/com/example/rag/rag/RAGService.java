package com.example.rag.rag;

import com.example.rag.App;
import com.example.rag.azure.ChatClient;
import com.example.rag.azure.EmbeddingClient;
import com.example.rag.azure.SearchClient;
import com.example.rag.chunk.TextChunker;
import com.example.rag.doc.DocxReader;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.logging.Logger;

public class RAGService {

    private static final Logger LOGGER =
            Logger.getLogger(App.class.getName());

    private final EmbeddingClient embeddingClient;
    private final ChatClient chatClient;
    private final SearchClient searchClient;

    public RAGService(EmbeddingClient embeddingClient,
                      ChatClient chatClient,
                      SearchClient searchClient) {
        this.embeddingClient = embeddingClient;
        this.chatClient = chatClient;
        this.searchClient = searchClient;
    }

    public void indexDocxFile(String filePath) throws Exception {
        String text = DocxReader.extractText(filePath);

        if (text == null || text.isBlank()) {
            LOGGER.warning("Plik " + filePath
                    + " jest pusty lub nie zawiera tekstu - pomijam indeksowanie.");
            App.CONSOLE.println("UWAGA: Plik jest pusty, pomijam: " + filePath);
            return;
        }

        LOGGER.info("=== SUROWY TEKST (PIERWSZE 2000 ZNAKÓW) ===");
        LOGGER.info(text.substring(0, Math.min(text.length(), 2000)));
        LOGGER.info("=== KONIEC SUROWEGO TEKSTU ===");

        // Twardy limit znaków z jednego pliku, np. 1 milion.
        int maxChars = 1_000_000;
        if (text.length() > maxChars) {
            LOGGER.warning("[WARN] Plik " + filePath + " ma " + text.length()
                    + " znaków. Ograniczam do " + maxChars + " pierwszych znaków.");
            text = text.substring(0, maxChars);
        }

        List<String> chunks = TextChunker.chunk(text, 2000, 200);
        LOGGER.info("LICZBA CHUNKÓW: " + chunks.size());

        for (int i = 0; i < Math.min(5, chunks.size()); i++) {
            String chunk = chunks.get(i);
            LOGGER.info("=== CHUNK " + (i + 1) + " (pierwsze 300 znaków) ===");
            LOGGER.info(chunk.substring(0, Math.min(chunk.length(), 300)));
            LOGGER.info("==============================");
        }

        int chunkId = 0;
        for (String chunk : chunks) {
            float[] vector = embeddingClient.createEmbeddingVector(chunk);
            searchClient.uploadChunk(filePath, chunkId, chunk, vector);
            chunkId++;
        }

        App.CONSOLE.println("Zaindeksowano plik " + filePath
                + " (" + chunks.size() + " fragmentów)");
    }

    public String answerQuestion(String question) throws Exception {
        String qLower = question.toLowerCase();
        int topK = 50;
        List<String> topChunks;

        // Tryb "globalny" - bardzo ogólne pytania.
        boolean isGlobalQuestion =
                qLower.contains("wszystkie aplikacje")
                || qLower.contains("aplikacje opisane w dokumentach")
                || qLower.contains("all applications")
                || qLower.contains("lista aplikacji");

        if (isGlobalQuestion) {
            topChunks = retrieveChunksSpreadAcrossFiles(question, 30, 2);
            // maksymalnie 30 fragmentów, maksymalnie 2 na dokument
        } else {
            topChunks = retrieveChunksGeneric(question, topK);
        }

        if (topChunks == null || topChunks.isEmpty()) {
            LOGGER.warning("Brak wyników z wyszukiwarki dla pytania: " + question);
            return "Nie znalazłem żadnych informacji w dokumentach dla tego pytania.";
        }

        String prompt = RAGPromptBuilder.buildPrompt(question, topChunks);
        return chatClient.ask(prompt);
    }

    public void listIndexedDocuments() throws Exception {
        // Proste zapytanie pełnotekstowe - pobieramy kilka dokumentów.
        // Wersja ta wymaga dedykowanego wsparcia w SearchClient,
        // aby zwracać sourceFile dla listy dokumentów.
        LOGGER.info("=== LISTA DOKUMENTÓW W INDEKSIE ===");
        LOGGER.info("Lista dokumentów jest wypisywana przez SearchClient.");
        LOGGER.info("========================================");
    }

    private List<String> retrieveChunksGeneric(String question, int topK)
            throws Exception {

        String keywordQuery = toKeywordQuery(question);
        String sectionPhrase = extractSectionPhrase(question);

        // 1. Keyword hits.
        List<SearchClient.SearchHit> baseHits =
                searchClient.searchHits(keywordQuery, topK);

        // 2. Dodatkowa próba po sekcyjnej frazie (np. 2-3 pierwsze słowa).
        List<SearchClient.SearchHit> sectionHits = new ArrayList<>();
        if (sectionPhrase != null && !sectionPhrase.isBlank()) {
            String sectionQuery = "\"" + sectionPhrase + "\"";
            List<SearchClient.SearchHit> extra = searchClient.searchHits(
                    sectionQuery, Math.max(10, topK / 2));
            sectionHits.addAll(extra);
        }

        // 3. Połączenie i deduplikacja.
        List<SearchClient.SearchHit> allHits = new ArrayList<>();
        allHits.addAll(baseHits);
        allHits.addAll(sectionHits);

        List<SearchClient.SearchHit> dedup = new ArrayList<>();
        for (SearchClient.SearchHit hit : allHits) {
            boolean already = dedup.stream().anyMatch(existing ->
                    Objects.equals(existing.content, hit.content)
                            && Objects.equals(existing.sourceFile, hit.sourceFile));

            if (!already) {
                dedup.add(hit);
            }
        }

        // 4. Przytnij do topK, zamień na Stringi.
        int limit = Math.min(topK, dedup.size());
        List<String> chunks = new ArrayList<>();

        for (int i = 0; i < limit; i++) {
            SearchClient.SearchHit hit = dedup.get(i);
            chunks.add("[SOURCE: " + hit.sourceFile + "]\n" + hit.content);
        }

        return chunks;
    }

    private String extractSectionPhrase(String question) {
        String q = toKeywordQuery(question);
        String[] tokens = q.split("\\s+");

        if (tokens.length == 0) {
            return "";
        }

        if (tokens.length == 1) {
            return tokens[0];
        }

        int limit = Math.min(3, tokens.length);
        StringBuilder sb = new StringBuilder();

        for (int i = 0; i < limit; i++) {
            if (i > 0) {
                sb.append(" ");
            }
            sb.append(tokens[i]);
        }

        return sb.toString();
    }

    private String toKeywordQuery(String question) {
        String q = question.toLowerCase();
        String[] stopwords = {
                "show", "give", "me", "the", "please", "for", "of", "to",
                "a", "an", "and", "or", "lista", "list", "wszystkie", "all"
        };

        for (String stopword : stopwords) {
            q = q.replace(" " + stopword + " ", " ");
        }

        q = q.replaceAll("[^\\p{L}\\p{N}\\s]", " ");
        q = q.replaceAll("\\s+", " ").trim();
        return q;
    }

    private List<String> retrieveChunksSpreadAcrossFiles(
            String question, int maxChunksTotal, int maxPerFile) throws Exception {

        // Bazowe wyszukiwanie po "*", żeby zebrać przekrój dokumentów.
        List<SearchClient.SearchHit> hits =
                searchClient.searchHits("*", maxChunksTotal * 3);

        Map<String, List<SearchClient.SearchHit>> byFile = new LinkedHashMap<>();

        for (SearchClient.SearchHit hit : hits) {
            String source = hit.sourceFile != null
                    ? hit.sourceFile : "(unknown)";
            byFile.computeIfAbsent(source, key -> new ArrayList<>()).add(hit);
        }

        List<String> chunks = new ArrayList<>();

        for (Map.Entry<String, List<SearchClient.SearchHit>> entry
                : byFile.entrySet()) {
            List<SearchClient.SearchHit> fileHits = entry.getValue();
            int take = Math.min(maxPerFile, fileHits.size());

            for (int i = 0; i < take; i++) {
                chunks.add("[SOURCE: " + entry.getKey() + "]\n"
                        + fileHits.get(i).content);

                if (chunks.size() >= maxChunksTotal) {
                    return chunks;
                }
            }
        }

        return chunks;
    }
}
