package com.prreview.entity;

import jakarta.persistence.*;

import java.time.Instant;

@Entity
@Table(name = "review_run")
public class ReviewRun {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false)
    private String repoFullName;

    @Column(nullable = false)
    private long prNumber;

    private String headSha;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private Status status;

    private int commentsPosted;

    @Lob
    private String errorMessage;

    @Column(nullable = false)
    private Instant createdAt;

    private Instant updatedAt;

    public ReviewRun() {
    }

    public ReviewRun(String repoFullName, long prNumber, String headSha) {
        this.repoFullName = repoFullName;
        this.prNumber = prNumber;
        this.headSha = headSha;
        this.status = Status.PENDING;
        this.createdAt = Instant.now();
        this.updatedAt = Instant.now();
    }

    public void markInProgress() {
        this.status = Status.IN_PROGRESS;
        this.updatedAt = Instant.now();
    }

    public void markCompleted(int commentsPosted) {
        this.status = Status.COMPLETED;
        this.commentsPosted = commentsPosted;
        this.updatedAt = Instant.now();
    }

    public void markFailed(String errorMessage) {
        this.status = Status.FAILED;
        this.errorMessage = errorMessage;
        this.updatedAt = Instant.now();
    }

    public enum Status {
        PENDING, IN_PROGRESS, COMPLETED, FAILED
    }

    public Long getId() {
        return id;
    }

    public String getRepoFullName() {
        return repoFullName;
    }

    public long getPrNumber() {
        return prNumber;
    }

    public String getHeadSha() {
        return headSha;
    }

    public Status getStatus() {
        return status;
    }

    public int getCommentsPosted() {
        return commentsPosted;
    }

    public String getErrorMessage() {
        return errorMessage;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }

    public Instant getUpdatedAt() {
        return updatedAt;
    }
}

