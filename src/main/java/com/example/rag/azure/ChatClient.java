
package com.example.rag.azure;

import com.example.rag.util.JsonUtils;
import com.fasterxml.jackson.databind.JsonNode;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.logging.Level;
import java.util.logging.Logger;

public class ChatClient {

    private static final Logger LOGGER =
            Logger.getLogger(ChatClient.class.getName());

    private final String endpoint;
    private final String apiKey;
    private final String deployment;

    private final HttpClient httpClient = HttpClient.newHttpClient();

    public ChatClient(String endpoint, String apiKey,
                      String deployment, String apiVersion) {
        this.endpoint = endpoint.trim().replaceAll("/+$", "");
        this.apiKey = apiKey;
        this.deployment = deployment;
    }

    public String ask(String prompt) throws Exception {

        // Azure OpenAI API v1
        String url = endpoint + "/openai/v1/chat/completions";

        ChatRequest.Message systemMsg = new ChatRequest.Message(
                "system",
                "Jesteś asystentem analizującym dokumenty. " +
                        "Odpowiadaj zwięźle i tylko na podstawie przekazanego kontekstu."
        );

        ChatRequest.Message userMsg =
                new ChatRequest.Message("user", prompt);

        ChatRequest requestBody =
                new ChatRequest(deployment, List.of(systemMsg, userMsg), 0.1);

        String body = JsonUtils.toJson(requestBody);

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
            LOGGER.log(Level.SEVERE,
                    "Błąd połączenia z Azure OpenAI.", e);
            throw e;
        }

        if (response.statusCode() != 200) {
            LOGGER.severe("Chat error: " + response.statusCode()
                    + " body: " + response.body());

            throw new RuntimeException(
                    "Chat error: " + response.statusCode()
                            + " body: " + response.body());
        }

        JsonNode root = JsonUtils.mapper().readTree(response.body());

        JsonNode choices = root.path("choices");

        if (!choices.isArray() || choices.isEmpty()) {
            throw new RuntimeException(
                    "Azure OpenAI zwróciło odpowiedź bez choices: "
                            + response.body());
        }

        JsonNode contentNode = choices.get(0)
                .path("message")
                .path("content");

        if (contentNode.isMissingNode() || contentNode.isNull()) {
            throw new RuntimeException(
                    "Azure OpenAI nie zwróciło treści odpowiedzi.");
        }

        return contentNode.asText();
    }

    public static class ChatRequest {
        public String model;
        public List<Message> messages;
        public double temperature;

        public ChatRequest(String model, List<Message> messages,
                           double temperature) {
            this.model = model;
            this.messages = messages;
            this.temperature = temperature;
        }

        public static class Message {
            public String role;
            public String content;

            public Message(String role, String content) {
                this.role = role;
                this.content = content;
            }
        }
    }
}
