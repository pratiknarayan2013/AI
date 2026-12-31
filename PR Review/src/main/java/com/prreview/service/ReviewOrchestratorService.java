package com.prreview.service;

import com.prreview.entity.ReviewRun;
import com.prreview.model.FileDiff;
import com.prreview.model.ReviewResult;
import com.prreview.repository.ReviewRunRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Orchestrates the end-to-end async review: fetch diff -> parse -> prompt LLM
 * per file -> aggregate findings -> post a single GitHub review. Runs on the
 * dedicated "reviewExecutor" pool so the webhook controller can return
 * immediately and avoid GitHub's delivery timeout.
 */
@Service
public class ReviewOrchestratorService {

    private static final Logger log = LoggerFactory.getLogger(ReviewOrchestratorService.class);

    /** Only review files with extensions relevant to a Java/Spring Boot backend. */
    private static final Set<String> REVIEWABLE_EXTENSIONS = Set.of("java", "kt", "xml", "yml", "yaml", "properties");

    private final GitHubClientService gitHubClientService;
    private final DiffParserService diffParserService;
    private final LlmReviewService llmReviewService;
    private final ReviewRunRepository reviewRunRepository;

    public ReviewOrchestratorService(GitHubClientService gitHubClientService,
                                      DiffParserService diffParserService,
                                      LlmReviewService llmReviewService,
                                      ReviewRunRepository reviewRunRepository) {
        this.gitHubClientService = gitHubClientService;
        this.diffParserService = diffParserService;
        this.llmReviewService = llmReviewService;
        this.reviewRunRepository = reviewRunRepository;
    }

    @Async("reviewExecutor")
    public void reviewPullRequestAsync(String owner, String repo, long prNumber, String headSha,
                                        String prTitle, String prBody, Long reviewRunId) {
        ReviewRun run = reviewRunRepository.findById(reviewRunId).orElse(null);
        try {
            if (run != null) {
                run.markInProgress();
                reviewRunRepository.save(run);
            }

            List<FileDiff> files = gitHubClientService.fetchChangedFiles(owner, repo, prNumber);
            log.info("Reviewing PR {}/{}#{}: {} changed files", owner, repo, prNumber, files.size());

            List<Map<String, Object>> comments = new ArrayList<>();
            List<String> fileSummaries = new ArrayList<>();

            for (FileDiff file : files) {
                if (!isReviewable(file)) {
                    continue;
                }
                diffParserService.populateAddedLines(file);
                if (file.getAddedLines().isEmpty()) {
                    continue;
                }
                String numberedPatch = diffParserService.renderNumberedPatch(file);
                ReviewResult result = llmReviewService.reviewFile(prTitle, prBody, file, numberedPatch);

                if (result.getSummary() != null && !result.getSummary().isBlank()) {
                    fileSummaries.add("**" + file.getFilename() + "**: " + result.getSummary());
                }

                if (result.getFindings() != null) {
                    Set<Integer> validLines = file.getAddedLines().stream()
                            .map(FileDiff.AddedLine::newLineNumber)
                            .collect(java.util.stream.Collectors.toSet());

                    for (ReviewResult.Finding finding : result.getFindings()) {
                        if (!validLines.contains(finding.getLine())) {
                            log.debug("Skipping finding with invalid line {} for file {}", finding.getLine(), file.getFilename());
                            continue;
                        }
                        comments.add(Map.of(
                                "path", file.getFilename(),
                                "line", finding.getLine(),
                                "side", "RIGHT",
                                "body", formatCommentBody(finding)
                        ));
                    }
                }
            }

            String summaryBody = buildSummaryBody(fileSummaries, comments.size());
            int posted = comments.isEmpty()
                    ? postSummaryOnly(owner, repo, prNumber, summaryBody)
                    : gitHubClientService.postReview(owner, repo, prNumber, headSha, summaryBody, comments);

            if (run != null) {
                run.markCompleted(posted);
                reviewRunRepository.save(run);
            }
            log.info("Completed AI review for {}/{}#{}: {} comments posted", owner, repo, prNumber, posted);

        } catch (Exception e) {
            log.error("AI review failed for {}/{}#{}", owner, repo, prNumber, e);
            if (run != null) {
                run.markFailed(e.getMessage());
                reviewRunRepository.save(run);
            }
        }
    }

    private int postSummaryOnly(String owner, String repo, long prNumber, String summaryBody) {
        gitHubClientService.postIssueComment(owner, repo, prNumber, summaryBody);
        return 0;
    }

    private boolean isReviewable(FileDiff file) {
        String name = file.getFilename();
        int dot = name.lastIndexOf('.');
        if (dot < 0) {
            return false;
        }
        return REVIEWABLE_EXTENSIONS.contains(name.substring(dot + 1).toLowerCase());
    }

    private String formatCommentBody(ReviewResult.Finding finding) {
        String icon = switch (finding.getSeverity() == null ? "" : finding.getSeverity().toUpperCase()) {
            case "CRITICAL" -> "🔴";
            case "HIGH" -> "🟠";
            case "MEDIUM" -> "🟡";
            default -> "🔵";
        };
        StringBuilder sb = new StringBuilder();
        sb.append(icon).append(" **[").append(nullToDash(finding.getCategory())).append("] ")
                .append(nullToDash(finding.getSeverity())).append("**\n\n")
                .append(finding.getMessage());
        if (finding.getSuggestion() != null && !finding.getSuggestion().isBlank()) {
            sb.append("\n\n**Suggestion:** ").append(finding.getSuggestion());
        }
        sb.append("\n\n*— AI PR Review Assistant*");
        return sb.toString();
    }

    private String buildSummaryBody(List<String> fileSummaries, int findingCount) {
        StringBuilder sb = new StringBuilder();
        sb.append("## 🤖 AI Code Review\n\n");
        sb.append("Found **").append(findingCount).append("** inline finding(s) across the changed files.\n\n");
        if (!fileSummaries.isEmpty()) {
            sb.append("### File summaries\n");
            fileSummaries.forEach(s -> sb.append("- ").append(s).append('\n'));
        }
        return sb.toString();
    }

    private String nullToDash(String s) {
        return s == null ? "-" : s;
    }
}

