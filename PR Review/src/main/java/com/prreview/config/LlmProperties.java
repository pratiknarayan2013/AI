package com.prreview.config;

import org.springframework.boot.context.properties.ConfigurationProperties;

@ConfigurationProperties(prefix = "llm")
public class LlmProperties {

    /** "openai" (or any OpenAI-compatible API) or "ollama" for a local model. */
    private String provider = "openai";

    private String apiKey;

    private String baseUrl = "https://api.openai.com/v1";

    private String model = "gpt-4o-mini";

    /** Max tokens of diff context sent per request - larger diffs are chunked. */
    private int maxDiffCharsPerChunk = 6000;

    private double temperature = 0.2;

    public String getProvider() {
        return provider;
    }

    public void setProvider(String provider) {
        this.provider = provider;
    }

    public String getApiKey() {
        return apiKey;
    }

    public void setApiKey(String apiKey) {
        this.apiKey = apiKey;
    }

    public String getBaseUrl() {
        return baseUrl;
    }

    public void setBaseUrl(String baseUrl) {
        this.baseUrl = baseUrl;
    }

    public String getModel() {
        return model;
    }

    public void setModel(String model) {
        this.model = model;
    }

    public int getMaxDiffCharsPerChunk() {
        return maxDiffCharsPerChunk;
    }

    public void setMaxDiffCharsPerChunk(int maxDiffCharsPerChunk) {
        this.maxDiffCharsPerChunk = maxDiffCharsPerChunk;
    }

    public double getTemperature() {
        return temperature;
    }

    public void setTemperature(double temperature) {
        this.temperature = temperature;
    }
}

