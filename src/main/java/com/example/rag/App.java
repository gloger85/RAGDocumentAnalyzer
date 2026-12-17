
package com.example.rag;

import com.example.rag.azure.ChatClient;
import com.example.rag.azure.EmbeddingClient;
import com.example.rag.azure.SearchClient;
import com.example.rag.rag.RAGService;

import java.io.IOException;
import java.io.PrintStream;
import java.util.Scanner;
import java.util.logging.*;

public class App {

    // Logger do pliku
    private static final Logger LOGGER =
            Logger.getLogger(App.class.getName());

    // Strumień do komunikatów dla użytkownika (konsola)
    public static final PrintStream CONSOLE = System.out;

    private static void configureLogging() throws IOException {
        LogManager logManager = LogManager.getLogManager();
        logManager.reset(); // wyczyść wszystkie domyślne handlery

        // Logger ROOT - wszystko przechodzi przez niego
        Logger rootLogger = Logger.getLogger("");

        // Handler do pliku
        FileHandler fileHandler = new FileHandler("rag.log", true);
        fileHandler.setFormatter(new SimpleFormatter());
        fileHandler.setLevel(Level.FINE);

        rootLogger.addHandler(fileHandler);
        // ustaw poziom ROOT na FINE aby obsłużyć również LOGGER.fine() i niższe poziomy
        rootLogger.setLevel(Level.FINE);

        // Nasz logger App też będzie używał tylko handlerów z ROOT
        LOGGER.setUseParentHandlers(true);
    }

    public static void main(String[] args) throws Exception {

        // Configure logging so that all logger output goes to the file only.
        configureLogging();

        // 1. Konfiguracja z env (OpenAI + Search)
        String openAiEndpoint =
                System.getenv("AZURE_OPENAI_ENDPOINT");

        String openAiKey =
                System.getenv("AZURE_OPENAI_API_KEY");

        String openAiEmbeddingDeploy =
                System.getenv().getOrDefault(
                        "AZURE_OPENAI_EMBEDDING_DEPLOYMENT",
                        "text-embedding-3-small");

        String openAiChatDeploy =
                System.getenv().getOrDefault(
                        "AZURE_OPENAI_CHAT_DEPLOYMENT",
                        "gpt-4.1-nano");

        String openAiApiVersion =
                System.getenv().getOrDefault(
                        "AZURE_OPENAI_API_VERSION",
                        "2024-08-01-preview");

        String searchEndpoint =
                System.getenv("AZURE_SEARCH_ENDPOINT");

        String searchKey =
                System.getenv("AZURE_SEARCH_API_KEY");

        String searchIndex =
                System.getenv().getOrDefault(
                        "AZURE_SEARCH_INDEX",
                        "documents-index");

        String searchApiVersion =
                System.getenv().getOrDefault(
                        "AZURE_SEARCH_API_VERSION",
                        "2023-11-01");

        if (openAiEndpoint == null || openAiKey == null ||
                searchEndpoint == null || searchKey == null) {

            CONSOLE.println("Brak wymaganych zmiennych środowiskowych.");
            CONSOLE.println("Ustaw co najmniej:");
            CONSOLE.println("  AZURE_OPENAI_ENDPOINT, AZURE_OPENAI_API_KEY");
            CONSOLE.println("  AZURE_SEARCH_ENDPOINT, AZURE_SEARCH_API_KEY");
            CONSOLE.println("Brak wymaganych zmiennych środowiskowych. Program zakończony.");

            LOGGER.severe("Brak wymaganych zmiennych środowiskowych.");
            return;
        }

        // Informacje konfiguracyjne - log do pliku, nie szum na konsoli
        LOGGER.info("OpenAI endpoint: " + openAiEndpoint);
        LOGGER.info("Embedding deployment: " + openAiEmbeddingDeploy);
        LOGGER.info("Chat deployment: " + openAiChatDeploy);
        LOGGER.info("Search endpoint: " + searchEndpoint);
        LOGGER.info("Search index: " + searchIndex);

        EmbeddingClient embeddingClient =
                new EmbeddingClient(openAiEndpoint, openAiKey,
                        openAiEmbeddingDeploy, openAiApiVersion);

        ChatClient chatClient =
                new ChatClient(openAiEndpoint, openAiKey,
                        openAiChatDeploy, openAiApiVersion);

        SearchClient searchClient =
                new SearchClient(searchEndpoint, searchKey,
                        searchIndex, searchApiVersion);

        RAGService ragService =
                new RAGService(embeddingClient, chatClient, searchClient);

        Scanner scanner = new Scanner(System.in);

        // === OPCJONALNE DODANIE NOWYCH DOKUMENTÓW ===
        CONSOLE.println("=== INDEKSOWANIE DOKUMENTÓW (opcjonalne) ===");
        CONSOLE.println("1) Zaindeksuj pojedyncze pliki DOCX");
        CONSOLE.println("2) Zaindeksuj wszystkie pliki DOCX z folderu");
        CONSOLE.println("n) Pomiń indeksowanie (użyj istniejącego indeksu)");
        CONSOLE.print("Wybierz opcję (1/2/n): ");

        String choice = scanner.nextLine().trim().toLowerCase();

        if (choice.equals("1")) {

            // TRYB: POJEDYNCZE PLIKI DOCX
            while (true) {

                CONSOLE.print("Ścieżka do pliku DOCX (ENTER aby zakończyć dodawanie): ");
                String docPath = scanner.nextLine().trim();

                if (docPath.isEmpty()) {
                    break;
                }

                java.io.File f = new java.io.File(docPath);

                if (!f.exists() || !f.isFile()) {
                    CONSOLE.println("Plik nie istnieje: " + docPath);
                    LOGGER.warning("Nieistniejący plik DOCX: " + docPath);
                    continue;
                }

                if (!docPath.toLowerCase().endsWith(".docx")) {
                    CONSOLE.println("To nie jest plik DOCX: " + docPath);
                    LOGGER.warning("Plik nie-DOCX pominięty: " + docPath);
                    continue;
                }

                try {
                    CONSOLE.println("Indeksuję: " + docPath);
                    LOGGER.info("Rozpoczęto indeksowanie pliku: " + docPath);

                    ragService.indexDocxFile(docPath);

                    LOGGER.info("Zakończono indeksowanie pliku: " + docPath);

                } catch (Exception e) {
                    CONSOLE.println("Błąd podczas indeksowania pliku "
                            + docPath + ": " + e.getMessage());

                    LOGGER.log(java.util.logging.Level.SEVERE,
                            "Błąd podczas indeksowania pliku " + docPath, e);
                }
            }

            CONSOLE.println("Dodawanie dokumentów zakończone.\n");

        } else if (choice.equals("2")) {

            // TRYB: CAŁY FOLDER DOCX
            CONSOLE.print("Podaj ścieżkę do folderu z plikami DOCX: ");
            String folderPath = scanner.nextLine().trim();

            java.io.File folder = new java.io.File(folderPath);

            if (!folder.exists() || !folder.isDirectory()) {

                CONSOLE.println("Podana ścieżka nie jest poprawnym folderem: "
                        + folderPath);

                LOGGER.warning("Niepoprawny folder do indeksowania: "
                        + folderPath);

            } else {

                CONSOLE.print("Czy przeszukać także podfoldery? (t/n): ");
                String recAns = scanner.nextLine().trim().toLowerCase();

                boolean recursive =
                        recAns.equals("t") ||
                                recAns.equals("tak") ||
                                recAns.equals("y") ||
                                recAns.equals("yes");

                java.util.List<java.io.File> docxFiles =
                        new java.util.ArrayList<>();

                if (recursive) {

                    // rekurencyjne zbieranie *.docx
                    java.util.Deque<java.io.File> stack =
                            new java.util.ArrayDeque<>();

                    stack.push(folder);

                    while (!stack.isEmpty()) {

                        java.io.File current = stack.pop();
                        java.io.File[] children = current.listFiles();

                        if (children == null) continue;

                        for (java.io.File f : children) {

                            if (f.isDirectory()) {
                                stack.push(f);

                            } else if (f.isFile()
                                    && f.getName().toLowerCase().endsWith(".docx")
                                    && !f.getName().startsWith("~$")) {

                                // pomijamy tymczasowe z Worda
                                docxFiles.add(f);
                            }
                        }
                    }

                } else {

                    // tylko bieżący folder, bez podfolderów
                    java.io.File[] files = folder.listFiles((dir, name) ->
                            name.toLowerCase().endsWith(".docx")
                                    && !name.startsWith("~$"));

                    if (files != null) {
                        docxFiles.addAll(java.util.Arrays.asList(files));
                    }
                }

                if (docxFiles.isEmpty()) {

                    CONSOLE.println("Nie znaleziono żadnych plików DOCX w folderze: "
                            + folderPath);

                    LOGGER.info("Brak plików DOCX w folderze: " + folderPath);

                } else {

                    CONSOLE.println("Znaleziono " + docxFiles.size()
                            + " plików DOCX. Rozpoczynam indeksowanie...");

                    LOGGER.info("Rozpoczynam indeksowanie "
                            + docxFiles.size()
                            + " plików DOCX z folderu: " + folderPath);

                    for (java.io.File f : docxFiles) {

                        String docPath = f.getAbsolutePath();

                        try {
                            CONSOLE.println("Indeksuję: " + docPath);
                            LOGGER.info("Rozpoczęto indeksowanie pliku: " + docPath);

                            ragService.indexDocxFile(docPath);

                            LOGGER.info("Zakończono indeksowanie pliku: " + docPath);

                        } catch (Exception e) {

                            CONSOLE.println("Błąd podczas indeksowania pliku "
                                    + docPath + ": " + e.getMessage());

                            LOGGER.log(java.util.logging.Level.SEVERE,
                                    "Błąd podczas indeksowania pliku "
                                            + docPath, e);
                        }
                    }

                    CONSOLE.println("Indeksowanie plików z folderu zakończone.\n");
                }
            }

        } else {

            // Pominięcie indeksowania
            CONSOLE.println("Pominięto indeksowanie nowych dokumentów – "
                    + "pracuję na istniejącym indeksie.\n");
        }

        // wyświetl listę zaindeksowanych dokumentów
        // dla użytkownika krótko, technicznie do logu
        try {

            LOGGER.info("Pobieranie listy dokumentów z indeksu: " + searchIndex);

            searchClient.printIndexedDocuments();

            CONSOLE.println();

        } catch (Exception e) {

            System.err.println("BŁĄD POBIERANIA DOKUMENTÓW Z AZURE SEARCH:");
            System.err.println("Typ błędu: " + e.getClass().getName());
            System.err.println("Komunikat: " + e.getMessage());

            e.printStackTrace();

            LOGGER.log(Level.SEVERE,
                    "Nie udało się pobrać listy dokumentów z indeksu", e);
        }

        // === PĘTLA "CHATOWA" ===
        CONSOLE.println("=== CHAT RAG "
                + "(wszystkie dokumenty w indeksie '" + searchIndex + "') ===");

        CONSOLE.println("Wpisz pytanie i wciśnij ENTER.");
        CONSOLE.println("Aby zakończyć, wpisz: exit");
        CONSOLE.println();

        while (true) {

            CONSOLE.print("TY: ");

            String question = scanner.nextLine().trim();

            if (question.equalsIgnoreCase("exit") ||
                    question.equalsIgnoreCase("quit")) {

                CONSOLE.println("Kończę działanie programu. "
                        + "Created by Andrzej Głogowski. ");

                LOGGER.info("Użytkownik zakończył działanie programu komendą: "
                        + question);

                break;
            }

            if (question.isEmpty()) {
                continue;
            }

            try {

                LOGGER.fine("Otrzymano pytanie użytkownika: " + question);

                String answer = ragService.answerQuestion(question);

                CONSOLE.println("RAG Chat ASSISTANT:");
                CONSOLE.println(answer);
                CONSOLE.println();

                LOGGER.fine("Zwrócono odpowiedź dla pytania.");

            } catch (Exception e) {

                CONSOLE.println("Wystąpił błąd podczas przetwarzania pytania: "
                        + e.getMessage());

                CONSOLE.println();

                LOGGER.log(Level.SEVERE,
                        "Błąd podczas przetwarzania pytania: " + question, e);
            }
        }

        scanner.close();

        LOGGER.info("Program zakończył działanie. "
                + "Created by Andrzej Głogowski. ");
    }
}
