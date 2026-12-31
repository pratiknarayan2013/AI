package com.prreview.service;

import com.prreview.model.FileDiff;
import org.springframework.stereotype.Component;

@Component
public class PromptBuilder {

    private static final String SYSTEM_PROMPT = """
            You are a senior staff software engineer performing an automated code review
            on a Spring Boot / Java pull request. You review ONLY the added lines of a diff
            (lines prefixed with their new-file line number below), looking for:
              - Bugs and logic errors
              - Security vulnerabilities (SQL/NoSQL injection, hardcoded secrets, SSRF, unsafe
                deserialization, missing authorization checks, path traversal, etc.)
              - Spring Boot anti-patterns (field injection instead of constructor injection,
                missing @Transactional where needed, blocking calls in reactive code, N+1 queries,
                leaking entities directly from REST controllers, catching generic Exception, etc.)
              - Performance issues and resource leaks
              - Missing null checks / improper exception handling

            Respond with STRICT JSON ONLY (no markdown fences, no prose outside the JSON) matching
            exactly this schema:
            {
              "summary": "one or two sentence overall summary of this file's changes",
              "findings": [
                {
                  "line": <int, must be one of the new-file line numbers shown in the diff>,
                  "severity": "LOW|MEDIUM|HIGH|CRITICAL",
                  "category": "BUG|SECURITY|PERFORMANCE|STYLE|SPRING_ANTI_PATTERN",
                  "message": "concise explanation of the issue",
                  "suggestion": "concrete fix or improvement"
                }
              ]
            }
            If there are no issues, return an empty "findings" array. Do not invent line numbers
            that are not present in the provided diff excerpt. Limit findings to real, actionable
            issues - avoid nitpicking formatting.
            """;

    public String systemPrompt() {
        return SYSTEM_PROMPT;
    }

    public String userPrompt(String prTitle, String prBody, FileDiff fileDiff, String numberedPatch) {
        return """
                Pull request title: %s
                Pull request description: %s

                File: %s (status: %s, +%d/-%d)

                Added lines (format "<new line number>: <code>"):
                %s

                Review only the added lines above. Return the JSON described in the system prompt.
                """.formatted(
                nullToEmpty(prTitle),
                nullToEmpty(prBody),
                fileDiff.getFilename(),
                fileDiff.getStatus(),
                fileDiff.getAdditions(),
                fileDiff.getDeletions(),
                numberedPatch
        );
    }

    private String nullToEmpty(String s) {
        return s == null ? "" : s;
    }
}

