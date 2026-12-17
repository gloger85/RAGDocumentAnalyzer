
package com.example.rag.rag;

import java.util.List;

public class RAGPromptBuilder {

    public static String buildPrompt(String question, List<String> retrievedChunks) {
        StringBuilder sb = new StringBuilder();

        sb.append(
                "Jesteś asystentem analizującym wiele fragmentów dokumentów (AID różnych aplikacji).\n" +
                        "Każdy fragment może pochodzić z INNEGO dokumentu/aplikacji (oznaczony w kontekście jako [SOURCE: ...]).\n" +
                        "Odpowiadasz TYLKO na podstawie podanego kontekstu.\n" +
                        "Jeśli pytanie dotyczy aplikacji ogólnie (np. 'wymień wszystkie aplikacje opisane w dokumentach'),\n" +
                        "to spróbuj zidentyfikować jak najwięcej różnych aplikacji na podstawie nazw i opisów w treści fragmentów.\n" +
                        "Dla każdej rozpoznanej aplikacji wypisz:\n" +
                        "- nazwę aplikacji (tak jak pojawia się w treści),\n" +
                        "- krótki cel biznesowy,\n" +
                        "- technologie (jeśli jest podana; jeśli nie, napisz wprost, że brak informacji).\n" +
                        "Jeżeli w kontekście pojawiają się tabele ([TABELA] ... [KONIEC TABELI]) z listą elementów, także możesz z nich korzystać.\n\n"
        );

        sb.append("KONTEKST:\n");
        for (int i = 0; i < retrievedChunks.size(); i++) {
            sb.append("### Fragment ").append(i + 1).append("\n\n");
            sb.append(retrievedChunks.get(i)).append("\n\n");
        }

        sb.append("PYTANIE UŻYTKOWNIKA:\n").append(question).append("\n");

        return sb.toString();
    }
}
