package com.example.RAG;

import org.springframework.boot.context.properties.ConfigurationProperties;

@ConfigurationProperties(prefix = "rag")
public class RagProperties {

    private String ollamaBaseUrl = "http://localhost:11434";
    private String chatModelName = "qwen3:1.7b";
    private String embeddingModelName = "nomic-embed-text";
    private String knowledgeBase = "classpath:base.txt";
    private boolean bootstrap = true;
    private String pgvectorHost = "localhost";
    private Integer pgvectorPort = 5432;
    private String pgvectorDatabase = "rag";
    private String pgvectorTable = "rag_embeddings";
    private String pgvectorUser = "rag";
    private String pgvectorPassword = "rag";
    private Integer pgvectorDimension = 768;
    private Boolean pgvectorUseIndex = true;
    private Integer pgvectorIndexListSize = 10;
    private Boolean pgvectorCreateTable = true;
    private Boolean pgvectorDropTableFirst = false;

    public String getOllamaBaseUrl() {
        return ollamaBaseUrl;
    }

    public void setOllamaBaseUrl(String ollamaBaseUrl) {
        this.ollamaBaseUrl = ollamaBaseUrl;
    }

    public String getChatModelName() {
        return chatModelName;
    }

    public void setChatModelName(String chatModelName) {
        this.chatModelName = chatModelName;
    }

    public String getEmbeddingModelName() {
        return embeddingModelName;
    }

    public void setEmbeddingModelName(String embeddingModelName) {
        this.embeddingModelName = embeddingModelName;
    }

    public String getKnowledgeBase() {
        return knowledgeBase;
    }

    public void setKnowledgeBase(String knowledgeBase) {
        this.knowledgeBase = knowledgeBase;
    }

    public boolean isBootstrap() {
        return bootstrap;
    }

    public void setBootstrap(boolean bootstrap) {
        this.bootstrap = bootstrap;
    }

    public String getPgvectorHost() {
        return pgvectorHost;
    }

    public void setPgvectorHost(String pgvectorHost) {
        this.pgvectorHost = pgvectorHost;
    }

    public Integer getPgvectorPort() {
        return pgvectorPort;
    }

    public void setPgvectorPort(Integer pgvectorPort) {
        this.pgvectorPort = pgvectorPort;
    }

    public String getPgvectorDatabase() {
        return pgvectorDatabase;
    }

    public void setPgvectorDatabase(String pgvectorDatabase) {
        this.pgvectorDatabase = pgvectorDatabase;
    }

    public String getPgvectorTable() {
        return pgvectorTable;
    }

    public void setPgvectorTable(String pgvectorTable) {
        this.pgvectorTable = pgvectorTable;
    }

    public String getPgvectorUser() {
        return pgvectorUser;
    }

    public void setPgvectorUser(String pgvectorUser) {
        this.pgvectorUser = pgvectorUser;
    }

    public String getPgvectorPassword() {
        return pgvectorPassword;
    }

    public void setPgvectorPassword(String pgvectorPassword) {
        this.pgvectorPassword = pgvectorPassword;
    }

    public Integer getPgvectorDimension() {
        return pgvectorDimension;
    }

    public void setPgvectorDimension(Integer pgvectorDimension) {
        this.pgvectorDimension = pgvectorDimension;
    }

    public Boolean getPgvectorUseIndex() {
        return pgvectorUseIndex;
    }

    public void setPgvectorUseIndex(Boolean pgvectorUseIndex) {
        this.pgvectorUseIndex = pgvectorUseIndex;
    }

    public Integer getPgvectorIndexListSize() {
        return pgvectorIndexListSize;
    }

    public void setPgvectorIndexListSize(Integer pgvectorIndexListSize) {
        this.pgvectorIndexListSize = pgvectorIndexListSize;
    }

    public Boolean getPgvectorCreateTable() {
        return pgvectorCreateTable;
    }

    public void setPgvectorCreateTable(Boolean pgvectorCreateTable) {
        this.pgvectorCreateTable = pgvectorCreateTable;
    }

    public Boolean getPgvectorDropTableFirst() {
        return pgvectorDropTableFirst;
    }

    public void setPgvectorDropTableFirst(Boolean pgvectorDropTableFirst) {
        this.pgvectorDropTableFirst = pgvectorDropTableFirst;
    }
}

