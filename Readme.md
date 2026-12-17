# RAG Document Analyzer

A Java-based Retrieval-Augmented Generation (RAG) application that processes Word documents, generates text embeddings and uses Azure AI Search and Azure OpenAI to answer questions based on document content.

## Project Overview

RAG Document Analyzer is designed to demonstrate how enterprise document knowledge can be made searchable and accessible through natural language queries.

The application allows users to:
- Load and extract text from DOCX documents.
- Split documents into smaller text chunks.
- Generate embeddings using Azure OpenAI.
- Store document chunks and embeddings in Azure AI Search.
- Retrieve relevant document content using full-text search.
- Generate contextual answers using Azure OpenAI GPT models.

## Architecture

```text
DOCX Documents
      |
      v
Document Extraction (Apache POI)
      |
      v
Text Chunking
      |
      v
Azure OpenAI Embeddings
      |
      v
Azure AI Search
      |
      v
Full-text Retrieval
      |
      v
RAG Prompt Builder
      |
      v
Azure OpenAI Chat Completion
      |
      v
Contextual Answer
```

## Technology Stack

| Technology | Purpose |
|---|---|
| Java 25 | Application development |
| Maven | Dependency management and build |
| Apache POI | DOCX document processing |
| Jackson | JSON serialization and parsing |
| Azure OpenAI | Embeddings and LLM responses |
| GPT-4.1-nano | Chat completion |
| text-embedding-3-small | Text embeddings |
| Azure AI Search | Document indexing and retrieval |
| IntelliJ IDEA | Development environment |
| Git / GitHub | Version control |

## Main Components

- **DocxReader / DocxExtractor** – document extraction.
- **TextChunker** – splitting extracted text into manageable chunks.
- **EmbeddingClient** – generating embeddings through Azure OpenAI.
- **SearchClient** – indexing and retrieving document chunks in Azure AI Search.
- **RAGPromptBuilder** – preparing context-aware prompts.
- **ChatClient** – communicating with Azure OpenAI chat completions.
- **RAGService** – coordinating the retrieval and generation workflow.

## Configuration

The application uses environment variables for Azure configuration.

Required variables:

```text
AZURE_OPENAI_ENDPOINT
AZURE_OPENAI_API_KEY
AZURE_OPENAI_EMBEDDING_DEPLOYMENT
AZURE_OPENAI_CHAT_DEPLOYMENT
AZURE_OPENAI_API_VERSION

AZURE_SEARCH_ENDPOINT
AZURE_SEARCH_API_KEY
AZURE_SEARCH_INDEX
AZURE_SEARCH_API_VERSION
```

Never commit API keys, credentials or other secrets to the repository.

## Running the Application

Requirements:
- JDK 25
- Maven
- Azure OpenAI resource with chat and embedding deployments.
- Azure AI Search service with a configured search index.

Build the project:

```bash
mvn clean package
```

Run the `com.example.rag.App` main class from IntelliJ IDEA after configuring the required environment variables.

The application provides an interactive console for indexing DOCX files and asking questions about indexed documents.

## Current Implementation Status

Implemented:
- DOCX text extraction.
- Text chunking.
- Azure OpenAI embedding generation.
- Azure AI Search document indexing.
- Full-text document retrieval.
- Context-aware LLM responses.
- Multi-document RAG prompt construction.

Current limitation:
- Embeddings are stored in Azure AI Search, while the current retrieval implementation uses full-text search. Native vector retrieval is a planned improvement.

## Roadmap

- Implement vector similarity search.
- Improve hybrid retrieval (keyword + vector search).
- Add document metadata and filtering.
- Improve error handling and monitoring.
- Add automated tests.
- Improve configuration and deployment management.

## Purpose

This project is a practical exploration of Java-based AI integration, cloud search services and Retrieval-Augmented Generation architecture.

It demonstrates hands-on experience with Java, REST APIs, Azure cloud services, document processing and LLM integration.