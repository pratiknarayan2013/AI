package com.prreview.model;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;

import java.util.List;

/**
 * Structured output expected back from the LLM for a single file review.
 * The prompt instructs the model to respond with exactly this JSON shape.
 */
@JsonIgnoreProperties(ignoreUnknown = true)
public class ReviewResult {

    private String summary;
    private List<Finding> findings;

    public String getSummary() {
        return summary;
    }

    public void setSummary(String summary) {
        this.summary = summary;
    }

    public List<Finding> getFindings() {
        return findings;
    }

    public void setFindings(List<Finding> findings) {
        this.findings = findings;
    }

    @JsonIgnoreProperties(ignoreUnknown = true)
    public static class Finding {
        private int line;
        private String severity; // LOW, MEDIUM, HIGH, CRITICAL
        private String category;  // BUG, SECURITY, PERFORMANCE, STYLE, SPRING_ANTI_PATTERN
        private String message;
        private String suggestion;

        public int getLine() {
            return line;
        }

        public void setLine(int line) {
            this.line = line;
        }

        public String getSeverity() {
            return severity;
        }

        public void setSeverity(String severity) {
            this.severity = severity;
        }

        public String getCategory() {
            return category;
        }

        public void setCategory(String category) {
            this.category = category;
        }

        public String getMessage() {
            return message;
        }

        public void setMessage(String message) {
            this.message = message;
        }

        public String getSuggestion() {
            return suggestion;
        }

        public void setSuggestion(String suggestion) {
            this.suggestion = suggestion;
        }
    }
}

