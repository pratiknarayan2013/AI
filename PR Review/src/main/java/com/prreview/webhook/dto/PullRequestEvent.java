package com.prreview.webhook.dto;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.fasterxml.jackson.annotation.JsonProperty;

/**
 * Minimal mapping of the GitHub "pull_request" webhook event payload.
 * Only fields relevant to the review flow are mapped; everything else is ignored.
 */
@JsonIgnoreProperties(ignoreUnknown = true)
public class PullRequestEvent {

    private String action; // opened, synchronize, reopened, edited, ...

    @JsonProperty("pull_request")
    private PullRequestDto pullRequest;

    private RepositoryDto repository;

    public String getAction() {
        return action;
    }

    public void setAction(String action) {
        this.action = action;
    }

    public PullRequestDto getPullRequest() {
        return pullRequest;
    }

    public void setPullRequest(PullRequestDto pullRequest) {
        this.pullRequest = pullRequest;
    }

    public RepositoryDto getRepository() {
        return repository;
    }

    public void setRepository(RepositoryDto repository) {
        this.repository = repository;
    }

    /** Actions worth triggering a fresh AI review for. */
    public boolean isReviewableAction() {
        return "opened".equals(action) || "synchronize".equals(action) || "reopened".equals(action)
                || "ready_for_review".equals(action);
    }
}

