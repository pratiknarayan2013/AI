package com.prreview.webhook.dto;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.fasterxml.jackson.annotation.JsonProperty;

@JsonIgnoreProperties(ignoreUnknown = true)
public class PullRequestDto {

    private long number;
    private String title;
    private String body;
    private String state;

    @JsonProperty("diff_url")
    private String diffUrl;

    @JsonProperty("html_url")
    private String htmlUrl;

    private BranchRef head;
    private BranchRef base;

    public long getNumber() {
        return number;
    }

    public void setNumber(long number) {
        this.number = number;
    }

    public String getTitle() {
        return title;
    }

    public void setTitle(String title) {
        this.title = title;
    }

    public String getBody() {
        return body;
    }

    public void setBody(String body) {
        this.body = body;
    }

    public String getState() {
        return state;
    }

    public void setState(String state) {
        this.state = state;
    }

    public String getDiffUrl() {
        return diffUrl;
    }

    public void setDiffUrl(String diffUrl) {
        this.diffUrl = diffUrl;
    }

    public String getHtmlUrl() {
        return htmlUrl;
    }

    public void setHtmlUrl(String htmlUrl) {
        this.htmlUrl = htmlUrl;
    }

    public BranchRef getHead() {
        return head;
    }

    public void setHead(BranchRef head) {
        this.head = head;
    }

    public BranchRef getBase() {
        return base;
    }

    public void setBase(BranchRef base) {
        this.base = base;
    }

    @JsonIgnoreProperties(ignoreUnknown = true)
    public static class BranchRef {
        private String sha;
        private String ref;

        public String getSha() {
            return sha;
        }

        public void setSha(String sha) {
            this.sha = sha;
        }

        public String getRef() {
            return ref;
        }

        public void setRef(String ref) {
            this.ref = ref;
        }
    }
}

