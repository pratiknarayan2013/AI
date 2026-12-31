package com.example.RAG;

import java.util.List;

public record ChatResponse(String answer, List<String> sources) {
}

