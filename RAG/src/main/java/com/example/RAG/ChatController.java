package com.example.RAG;

import dev.langchain4j.data.document.Document;
import dev.langchain4j.service.Result;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;

import java.util.List;

@RestController
@RequestMapping("/api")
public class ChatController {

    private static final Logger log = LoggerFactory.getLogger(ChatController.class);

    private final RagAssistant ragAssistant;
    private final Document knowledgeBaseDocument;

    public ChatController(RagAssistant ragAssistant, Document knowledgeBaseDocument) {
        this.ragAssistant = ragAssistant;
        this.knowledgeBaseDocument = knowledgeBaseDocument;
    }

    @PostMapping("/chat")
    public ChatResponse chat(@RequestBody ChatRequest request) {
        if (request == null || request.message() == null || request.message().isBlank()) {
            log.warn("Rejected chat request with blank message");
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "message must not be blank");
        }

        log.info("Received chat request: \"{}\"", request.message());

        long startedAt = System.currentTimeMillis();
        Result<String> result = ragAssistant.chat(request.message());
        long elapsedMs = System.currentTimeMillis() - startedAt;

        log.info("Generated answer in {} ms: \"{}\"", elapsedMs, result);

        List<String> sources = result.sources().stream()
                .map(content -> content.textSegment().text())
                .toList();
        ChatResponse response = new ChatResponse(result.content(), sources);
        log.debug("Returning chat response: {}", response);

        return response;
    }
}

