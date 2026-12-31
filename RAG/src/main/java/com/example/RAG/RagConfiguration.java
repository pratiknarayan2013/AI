package com.example.RAG;

import dev.langchain4j.data.document.Document;
import dev.langchain4j.data.document.splitter.DocumentSplitters;
import dev.langchain4j.data.segment.TextSegment;
import dev.langchain4j.memory.chat.MessageWindowChatMemory;
import dev.langchain4j.model.chat.ChatLanguageModel;
import dev.langchain4j.model.embedding.EmbeddingModel;
import dev.langchain4j.model.ollama.OllamaChatModel;
import dev.langchain4j.model.ollama.OllamaEmbeddingModel;
import dev.langchain4j.rag.content.retriever.ContentRetriever;
import dev.langchain4j.rag.content.retriever.EmbeddingStoreContentRetriever;
import dev.langchain4j.service.AiServices;
import dev.langchain4j.store.embedding.EmbeddingStore;
import dev.langchain4j.store.embedding.EmbeddingStoreIngestor;
import dev.langchain4j.store.embedding.pgvector.PgVectorEmbeddingStore;
import org.springframework.boot.CommandLineRunner;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.io.Resource;
import org.springframework.core.io.ResourceLoader;
import org.springframework.util.StreamUtils;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.ResultSet;
import java.sql.Statement;
import java.time.Duration;

@Configuration
@EnableConfigurationProperties(RagProperties.class)
public class RagConfiguration {

    @Bean
    public ChatLanguageModel chatLanguageModel(RagProperties properties) {
        return OllamaChatModel.builder()
                .baseUrl(properties.getOllamaBaseUrl())
                .modelName(properties.getChatModelName())
                .temperature(0.0)
                .timeout(Duration.ofMinutes(2))
                .build();
    }

    @Bean
    public EmbeddingModel embeddingModel(RagProperties properties) {
        return OllamaEmbeddingModel.builder()
                .baseUrl(properties.getOllamaBaseUrl())
                .modelName(properties.getEmbeddingModelName())
                .timeout(Duration.ofMinutes(2))
                .build();
    }

    @Bean
    public EmbeddingStore<TextSegment> embeddingStore(RagProperties properties) {
        return PgVectorEmbeddingStore.builder()
                .host(properties.getPgvectorHost())
                .port(properties.getPgvectorPort())
                .database(properties.getPgvectorDatabase())
                .table(properties.getPgvectorTable())
                .user(properties.getPgvectorUser())
                .password(properties.getPgvectorPassword())
                .dimension(properties.getPgvectorDimension())
                .useIndex(properties.getPgvectorUseIndex())
                .indexListSize(properties.getPgvectorIndexListSize())
                .createTable(properties.getPgvectorCreateTable())
                .dropTableFirst(properties.getPgvectorDropTableFirst())
                .build();
    }

    @Bean
    public ContentRetriever contentRetriever(EmbeddingStore<TextSegment> embeddingStore, EmbeddingModel embeddingModel) {
        return EmbeddingStoreContentRetriever.builder()
                .embeddingStore(embeddingStore)
                .embeddingModel(embeddingModel)
                .maxResults(3)
                .minScore(0.0) // ensures the stored row is always returned during testing
                .build();
    }

    @Bean
    public RagAssistant ragAssistant(ChatLanguageModel chatLanguageModel, ContentRetriever contentRetriever) {
        return AiServices.builder(RagAssistant.class)
                .chatLanguageModel(chatLanguageModel)
                .chatMemory(MessageWindowChatMemory.withMaxMessages(10))
                .contentRetriever(contentRetriever)
                .build();
    }

    @Bean
    public Document knowledgeBaseDocument(ResourceLoader resourceLoader, RagProperties properties) throws IOException {
        Resource resource = resourceLoader.getResource(properties.getKnowledgeBase());
        try (var inputStream = resource.getInputStream()) {
            String content = StreamUtils.copyToString(inputStream, StandardCharsets.UTF_8);
            return Document.from(content);
        }
    }

    @Bean
    public EmbeddingStoreIngestor embeddingStoreIngestor(EmbeddingStore<TextSegment> embeddingStore,
                                                         EmbeddingModel embeddingModel) {
        return EmbeddingStoreIngestor.builder()
                .documentSplitter(DocumentSplitters.recursive(500, 0))
                .embeddingStore(embeddingStore)
                .embeddingModel(embeddingModel)
                .build();
    }

    @Bean
    @ConditionalOnProperty(prefix = "rag", name = "bootstrap", havingValue = "true", matchIfMissing = true)
    public CommandLineRunner bootstrapKnowledgeBase(EmbeddingStoreIngestor ingestor,
                                                     Document knowledgeBaseDocument,
                                                     RagProperties properties) {
        return args -> {
            if (tableHasRows(properties)) {
                return; // already ingested on a previous run, skip to avoid duplicate rows
            }
            ingestor.ingest(knowledgeBaseDocument);
        };
    }

    private boolean tableHasRows(RagProperties properties) {
        String url = "jdbc:postgresql://%s:%d/%s".formatted(
                properties.getPgvectorHost(), properties.getPgvectorPort(), properties.getPgvectorDatabase());
        String sql = "SELECT 1 FROM " + properties.getPgvectorTable() + " LIMIT 1";
        try (Connection connection = DriverManager.getConnection(url, properties.getPgvectorUser(), properties.getPgvectorPassword());
             Statement statement = connection.createStatement();
             ResultSet resultSet = statement.executeQuery(sql)) {
            return resultSet.next();
        } catch (Exception e) {
            // table may not exist yet (first run) - treat as empty
            return false;
        }
    }
}

