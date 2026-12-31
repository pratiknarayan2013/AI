package com.example.RAG;

import dev.langchain4j.service.Result;
import dev.langchain4j.service.SystemMessage;

public interface RagAssistant {

    @SystemMessage("""
            You are a concise company policy assistant.
            Answer the user's question directly in one short sentence using the provided context.
            Do not explain what is missing, do not hedge, and do not add disclaimers.
            Only say "I don't know based on the available documents." if the topic is not mentioned at all in the context.
            """)
    Result<String> chat(String message);
}

