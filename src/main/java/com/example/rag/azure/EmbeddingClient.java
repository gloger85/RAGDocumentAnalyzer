
package com.example.rag.azure;

import com.example.rag.util.JsonUtils;
import com.fasterxml.jackson.databind.JsonNode;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;

public class EmbeddingClient {

    private final String endpoint;
    private final String apiKey;
    private final String deployment;
    private final String apiVersion;
    private final HttpClient httpClient = HttpClient.newHttpClient();

    public EmbeddingClient(String endpoint, String apiKey,
                           String deployment, String apiVersion) {
        this.endpoint = endpoint.trim().replaceAll("/+$", "");
        this.apiKey = apiKey;
        this.deployment = deployment;
        this.apiVersion = apiVersion;
    }

    public float[] createEmbeddingVector(String input) throws Exception {

        String url = String.format(
                "%s/openai/deployments/%s/embeddings?api-version=%s",
                endpoint, deployment, apiVersion);

        String body = JsonUtils.toJson(new EmbeddingRequest(input));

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
            throw new RuntimeException("Embedding error: "
                    + response.statusCode()
                    + " body: " + response.body());
        }

        JsonNode root = JsonUtils.mapper().readTree(response.body());
        JsonNode embeddingNode =
                root.path("data").get(0).path("embedding");

        float[] vector = new float[embeddingNode.size()];

        for (int i = 0; i < embeddingNode.size(); i++) {
            vector[i] = (float) embeddingNode.get(i).asDouble();
        }

        return vector;
    }

    public static class EmbeddingRequest {

        public String input;

        public EmbeddingRequest(String input) {
            this.input = input;
        }
    }
}
