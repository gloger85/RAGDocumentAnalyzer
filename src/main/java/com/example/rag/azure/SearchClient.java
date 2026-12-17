package com.example.rag.azure;

import com.example.rag.App;
import com.example.rag.util.JsonUtils;
import com.fasterxml.jackson.databind.JsonNode;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.logging.Logger;

public class SearchClient {

    private final String endpoint;
    private final String apiKey;
    private final String indexName;
    private final String apiVersion;
    private final HttpClient httpClient = HttpClient.newHttpClient();

    // Logger do pliku
    private static final Logger LOGGER =
            Logger.getLogger(SearchClient.class.getName());

    public SearchClient(String endpoint, String apiKey,
                        String indexName, String apiVersion) {
        this.endpoint = endpoint.trim().replaceAll("/+$", "");

        System.out.println("Azure AI Search endpoint: ["
                + this.endpoint + "]");
        this.apiKey = apiKey;
        this.indexName = indexName;
        this.apiVersion = apiVersion;
    }

    public class SearchHit {
        public final String content;
        public final String sourceFile;

        public SearchHit(String content, String sourceFile) {
            this.content = content;
            this.sourceFile = sourceFile;
        }
    }

    public List<SearchHit> getRepresentativeChunksPerFile(
            int chunksPerFile, int maxFiles) throws Exception {

        String url = String.format(
                "%s/indexes/%s/docs/search?api-version=%s",
                endpoint, indexName, apiVersion);

        String body = """
                {
                  "search": "*",
                  "top": 5000,
                  "select": "content,sourceFile"
                }
                """;

        HttpRequest request = HttpRequest.newBuilder()
                .uri(URI.create(url))
                .header("Content-Type", "application/json")
                .header("api-key", apiKey)
                .POST(HttpRequest.BodyPublishers.ofString(
                        body, StandardCharsets.UTF_8))
                .build();

        HttpResponse<String> response = httpClient.send(
                request, HttpResponse.BodyHandlers.ofString());

        if (response.statusCode() != 200) {
            throw new RuntimeException("Search query error (global): "
                    + response.statusCode() + " body: " + response.body());
        }

        JsonNode root = JsonUtils.mapper().readTree(response.body());
        JsonNode valueNode = root.path("value");

        // Grupowanie po sourceFile
        Map<String, List<String>> byFile = new LinkedHashMap<>();

        for (JsonNode doc : valueNode) {
            String src = doc.path("sourceFile").asText(null);
            String text = doc.path("content").asText(null);

            if (src == null || src.isBlank() || text == null || text.isBlank()) {
                continue;
            }

            byFile.computeIfAbsent(src, k -> new ArrayList<>()).add(text);
        }

        List<SearchHit> result = new ArrayList<>();
        int filesCount = 0;

        // Z każdego pliku weź max chunksPerFile fragmentów
        outer:
        for (Map.Entry<String, List<String>> e : byFile.entrySet()) {
            String src = e.getKey();
            List<String> texts = e.getValue();

            int take = Math.min(chunksPerFile, texts.size());
            for (int i = 0; i < take; i++) {
                result.add(new SearchHit(texts.get(i), src));
            }

            filesCount++;
            if (filesCount >= maxFiles) {
                break outer;
            }
        }

        return result;
    }

    public void uploadChunk(String filePath, int chunkId,
                            String content, float[] vector) throws Exception {

        String url = String.format(
                "%s/indexes/%s/docs/index?api-version=%s",
                endpoint, indexName, apiVersion);

        String safeId = makeSafeId(filePath, chunkId);

        String body = """
                {
                  "value": [
                    {
                      "@search.action": "upload",
                      "id": %s,
                      "content": %s,
                      "sourceFile": %s,
                      "chunkId": %d,
                      "contentVector": %s
                    }
                  ]
                }
                """.formatted(
                jsonString(safeId),
                jsonString(content),
                jsonString(filePath),
                chunkId,
                vectorToJsonArray(vector)
        );

        HttpRequest request = HttpRequest.newBuilder()
                .uri(URI.create(url))
                .header("Content-Type", "application/json")
                .header("api-key", apiKey)
                .POST(HttpRequest.BodyPublishers.ofString(
                        body, StandardCharsets.UTF_8))
                .build();

        HttpResponse<String> response = httpClient.send(
                request, HttpResponse.BodyHandlers.ofString());

        if (response.statusCode() >= 300) {
            throw new RuntimeException("Search upload error: "
                    + response.statusCode() + " body: " + response.body());
        }
    }

    /**
     * Generuje bezpieczny identyfikator dokumentu do Azure AI Search.
     * Dozwolone znaki: litery, cyfry, -, _.
     */
    private static String makeSafeId(String filePath, int chunkId) {
        // wyciągnij samą nazwę pliku z pełnej ścieżki
        String fileName = filePath;
        int slash = Math.max(filePath.lastIndexOf('/'), filePath.lastIndexOf('\\'));
        if (slash >= 0 && slash + 1 < filePath.length()) {
            fileName = filePath.substring(slash + 1);
        }

        // zamień wszystko poza [A-Za-z0-9_-] na podkreślenie
        fileName = fileName.replaceAll("[^A-Za-z0-9_-]", "_");

        // dodaj numer chunka
        return fileName + "_chunk_" + chunkId;
    }

    public List<SearchHit> searchHits(String query, int topK) throws Exception {
        String url = String.format(
                "%s/indexes/%s/docs/search?api-version=%s",
                endpoint, indexName, apiVersion);

        String safeQuery = query.replace("\"", "\\\"");

        String body = """
                {
                  "search": "%s",
                  "top": %d,
                  "select": "content,sourceFile"
                }
                """.formatted(safeQuery, topK);

        HttpRequest request = HttpRequest.newBuilder()
                .uri(URI.create(url))
                .header("Content-Type", "application/json")
                .header("api-key", apiKey)
                .POST(HttpRequest.BodyPublishers.ofString(
                        body, StandardCharsets.UTF_8))
                .build();

        HttpResponse<String> response;
        try {
            response = httpClient.send(
                    request, HttpResponse.BodyHandlers.ofString());
        } catch (Exception e) {
            LOGGER.log(java.util.logging.Level.SEVERE,
                    "Błąd połączenia z Azure Search (handshake / sieć).", e);
            throw e;
        }

        if (response.statusCode() != 200) {
            throw new RuntimeException("Search query error: "
                    + response.statusCode() + " body: " + response.body());
        }

        JsonNode root = JsonUtils.mapper().readTree(response.body());
        JsonNode valueNode = root.path("value");

        List<SearchHit> hits = new ArrayList<>();
        for (JsonNode doc : valueNode) {
            String text = doc.path("content").asText(null);
            String src = doc.path("sourceFile").asText(null);
            if (text != null && !text.isBlank()) {
                hits.add(new SearchHit(text, src));
            }
        }

        return hits;
    }

    public List<String> searchTopChunks(String question, int topK) throws Exception {
        String url = String.format(
                "%s/indexes/%s/docs/search?api-version=%s",
                endpoint, indexName, apiVersion);

        // Używamy treści pytania jako zapytania full-text do Azure Search
        // Prosty escape cudzysłowów, żeby nie popsuć JSON-a
        String safeQuestion = question.replace("\"", "\\\"");

        String body = """
                {
                  "search": "%s",
                  "top": %d,
                  "select": "content,sourceFile,chunkId"
                }
                """.formatted(safeQuestion, topK);

        HttpRequest request = HttpRequest.newBuilder()
                .uri(URI.create(url))
                .header("Content-Type", "application/json")
                .header("api-key", apiKey)
                .POST(HttpRequest.BodyPublishers.ofString(
                        body, StandardCharsets.UTF_8))
                .build();

        HttpResponse<String> response = httpClient.send(
                request, HttpResponse.BodyHandlers.ofString());

        LOGGER.info("SEARCH STATUS: " + response.statusCode());
        LOGGER.fine("SEARCH RAW BODY: " + response.body());

        if (response.statusCode() != 200) {
            throw new RuntimeException("Search query error: "
                    + response.statusCode() + " body: " + response.body());
        }

        JsonNode root = JsonUtils.mapper().readTree(response.body());
        JsonNode valueNode = root.path("value");

        List<String> chunks = new ArrayList<>();
        for (JsonNode doc : valueNode) {
            String text = doc.path("content").asText();
            if (text != null && !text.isBlank()) {
                chunks.add(text);
            }
        }

        return chunks;
    }

    private static String jsonString(String value) {
        if (value == null) {
            return "null";
        }
        return "\"" + value
                .replace("\\", "\\\\")
                .replace("\"", "\\\"")
                .replace("\n", "\\n")
                .replace("\r", "\\r")
                .replace("\t", "\\t") + "\"";
    }

    private static String vectorToJsonArray(float[] vector) {
        StringBuilder sb = new StringBuilder();
        sb.append("[");
        for (int i = 0; i < vector.length; i++) {
            if (i > 0) {
                sb.append(",");
            }
            sb.append(vector[i]);
        }
        sb.append("]");
        return sb.toString();
    }

    public void printIndexedDocuments() throws Exception {
        String url = String.format(
                "%s/indexes/%s/docs/search?api-version=%s",
                endpoint, indexName, apiVersion);

        // Proste zapytanie: weź do 1000 dokumentów
        String body = """
                {
                  "search": "*",
                  "top": 1000,
                  "select": "sourceFile,chunkId"
                }
                """;

        HttpRequest request = HttpRequest.newBuilder()
                .uri(URI.create(url))
                .header("Content-Type", "application/json")
                .header("api-key", apiKey)
                .POST(HttpRequest.BodyPublishers.ofString(
                        body, StandardCharsets.UTF_8))
                .build();

        HttpResponse<String> response = httpClient.send(
                request, HttpResponse.BodyHandlers.ofString());

        if (response.statusCode() != 200) {
            throw new RuntimeException("Search query error (list docs): "
                    + response.statusCode() + " body: " + response.body());
        }

        JsonNode root = JsonUtils.mapper().readTree(response.body());
        JsonNode valueNode = root.path("value");

        java.util.Set<String> files = new java.util.LinkedHashSet<>();
        for (JsonNode doc : valueNode) {
            String sourceFile = doc.path("sourceFile").asText();
            if (sourceFile != null && !sourceFile.isBlank()) {
                files.add(sourceFile);
            }
        }

        App.CONSOLE.println("=== DOKUMENTY ZAIndeksowane W INDEKSIE '"
                + indexName + "' ===");
        if (files.isEmpty()) {
            App.CONSOLE.println("(Brak dokumentów w indeksie)");
        } else {
            int i = 1;
            for (String f : files) {
                String fileName = f;
                int slash = Math.max(f.lastIndexOf('/'), f.lastIndexOf('\\'));
                if (slash >= 0 && slash + 1 < f.length()) {
                    fileName = f.substring(slash + 1);
                }
                App.CONSOLE.println(i + ". " + fileName + " [" + f + "]");
                i++;
            }
        }
        App.CONSOLE.println("========================================");
    }
}
