package com.prreview.config;

import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * Configuration for the local Ollama-based RAG/LLM provider, e.g.:
 *   rag.ollama-base-url=http://localhost:11434
 *   rag.chat-model-name=qwen3:1.7b
 */
@ConfigurationProperties(prefix = "rag")
public class RagProperties {

    private String ollamaBaseUrl = "http://localhost:11434";

    private String chatModelName = "qwen3:1.7b";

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
}

