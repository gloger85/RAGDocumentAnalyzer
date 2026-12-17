
package com.example.rag;

import com.example.rag.azure.ChatClient;

public class ChatClientTest {

    public static void main(String[] args) throws Exception {

        String endpoint = System.getenv("AZURE_OPENAI_ENDPOINT");
        String apiKey = System.getenv("AZURE_OPENAI_API_KEY");
       // String deployment = System.getenv("AZURE_OPENAI_CHAT_DEPLOYMENT");
        String deployment = "gpt-4.1-nano";
        ChatClient client = new ChatClient(
                endpoint,
                apiKey,
                deployment,
                ""
        );

        if (deployment == null || deployment.isBlank()) {
            throw new IllegalStateException(
                    "Brak zmiennej AZURE_OPENAI_CHAT_DEPLOYMENT"
            );
        }

        String answer = client.ask(
                "Napisz jedno zdanie potwierdzające, że połączenie z LLM działa."
        );

        System.out.println("\nODPOWIEDŹ LLM:");
        System.out.println(answer);
    }
}
