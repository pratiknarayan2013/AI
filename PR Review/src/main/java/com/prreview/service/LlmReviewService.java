package com.prreview.service;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.prreview.config.LlmProperties;
import com.prreview.config.RagProperties;
import com.prreview.model.FileDiff;
import com.prreview.model.ReviewResult;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.stereotype.Service;
import org.springframework.web.reactive.function.client.WebClient;

import java.util.List;
import java.util.Map;

/**
 * Calls an LLM (OpenAI-compatible API or local Ollama) with a structured
 * prompt and parses the strict-JSON response into a ReviewResult.
 */
@Service
public class LlmReviewService {

    private static final Logger log = LoggerFactory.getLogger(LlmReviewService.class);

    private final WebClient llmWebClient;
    private final WebClient ollamaWebClient;
    private final LlmProperties llmProperties;
    private final RagProperties ragProperties;
    private final PromptBuilder promptBuilder;
    private final ObjectMapper objectMapper;

    public LlmReviewService(WebClient llmWebClient,
                             @Qualifier("ollamaWebClient") WebClient ollamaWebClient,
                             LlmProperties llmProperties,
                             RagProperties ragProperties,
                             PromptBuilder promptBuilder, ObjectMapper objectMapper) {
        this.llmWebClient = llmWebClient;
        this.ollamaWebClient = ollamaWebClient;
        this.llmProperties = llmProperties;
        this.ragProperties = ragProperties;
        this.promptBuilder = promptBuilder;
        this.objectMapper = objectMapper;
    }

    public ReviewResult reviewFile(String prTitle, String prBody, FileDiff fileDiff, String numberedPatch) {
        if (numberedPatch == null || numberedPatch.isBlank()) {
            ReviewResult empty = new ReviewResult();
            empty.setSummary("No added lines to review.");
            empty.setFindings(List.of());
            return empty;
        }

        String system = promptBuilder.systemPrompt();
        String user = promptBuilder.userPrompt(prTitle, prBody, fileDiff, numberedPatch);

        String rawJson;
        try {
            rawJson = "ollama".equalsIgnoreCase(llmProperties.getProvider())
                    ? callOllama(system, user)
                    : callOpenAiCompatible(system, user);
        } catch (Exception e) {
            log.error("LLM call failed for file {}: {}", fileDiff.getFilename(), e.getMessage());
            ReviewResult failed = new ReviewResult();
            failed.setSummary("LLM call failed: " + e.getMessage());
            failed.setFindings(List.of());
            return failed;
        }

        return parseJsonResult(rawJson, fileDiff.getFilename());
    }

    @SuppressWarnings("unchecked")
    private String callOpenAiCompatible(String system, String user) {
        Map<String, Object> body = Map.of(
                "model", llmProperties.getModel(),
                "temperature", llmProperties.getTemperature(),
                "response_format", Map.of("type", "json_object"),
                "messages", List.of(
                        Map.of("role", "system", "content", system),
                        Map.of("role", "user", "content", user)
                )
        );

        Map<String, Object> response = llmWebClient.post()
                .uri("/chat/completions")
                .headers(h -> {
                    if (llmProperties.getApiKey() != null && !llmProperties.getApiKey().isBlank()) {
                        h.setBearerAuth(llmProperties.getApiKey());
                    }
                })
                .bodyValue(body)
                .retrieve()
                .bodyToMono(Map.class)
                .block();

        List<Map<String, Object>> choices = (List<Map<String, Object>>) response.get("choices");
        Map<String, Object> message = (Map<String, Object>) choices.get(0).get("message");
        return (String) message.get("content");
    }

    @SuppressWarnings("unchecked")
    private String callOllama(String system, String user) {
        Map<String, Object> body = Map.of(
                "model", ragProperties.getChatModelName(),
                "stream", false,
                "format", "json",
                "messages", List.of(
                        Map.of("role", "system", "content", system),
                        Map.of("role", "user", "content", user)
                )
        );

        Map<String, Object> response = ollamaWebClient.post()
                .uri("/api/chat")
                .bodyValue(body)
                .retrieve()
                .bodyToMono(Map.class)
                .block();

        Map<String, Object> message = (Map<String, Object>) response.get("message");
        return (String) message.get("content");
    }

    private ReviewResult parseJsonResult(String rawJson, String filename) {
        try {
            String cleaned = stripMarkdownFences(stripThinkTags(rawJson));
            return objectMapper.readValue(cleaned, ReviewResult.class);
        } catch (Exception e) {
            log.warn("Failed to parse LLM JSON response for {}: {}", filename, e.getMessage());
            ReviewResult fallback = new ReviewResult();
            fallback.setSummary("Model did not return valid JSON; raw response logged.");
            fallback.setFindings(List.of());
            log.debug("Raw LLM response for {}: {}", filename, rawJson);
            return fallback;
        }
    }

    /** Strips <think>...</think> reasoning blocks some local models (e.g. qwen3) emit before the answer. */
    private String stripThinkTags(String raw) {
        if (raw == null) {
            return null;
        }
        return raw.replaceAll("(?s)<think>.*?</think>", "").trim();
    }

    private String stripMarkdownFences(String raw) {
        if (raw == null) {
            return "{}";
        }
        String trimmed = raw.trim();
        if (trimmed.startsWith("```")) {
            trimmed = trimmed.replaceFirst("^```(json)?", "").trim();
            if (trimmed.endsWith("```")) {
                trimmed = trimmed.substring(0, trimmed.length() - 3).trim();
            }
        }
        return trimmed;
    }
}

