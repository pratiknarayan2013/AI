package com.prreview.service;

import com.prreview.config.GitHubProperties;
import com.prreview.model.FileDiff;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.web.reactive.function.client.WebClient;

import java.util.List;
import java.util.Map;

@Service
public class GitHubClientService {

    private static final Logger log = LoggerFactory.getLogger(GitHubClientService.class);

    private final WebClient githubWebClient;
    private final GitHubProperties props;

    public GitHubClientService(WebClient githubWebClient, GitHubProperties props) {
        this.githubWebClient = githubWebClient;
        this.props = props;
    }

    /** GET /repos/{owner}/{repo}/pulls/{pr}/files - list of changed files with unified diff patches. */
    @SuppressWarnings("unchecked")
    public List<FileDiff> fetchChangedFiles(String owner, String repo, long prNumber) {
        List<Map<String, Object>> raw = githubWebClient.get()
                .uri("/repos/{owner}/{repo}/pulls/{pr}/files?per_page=100", owner, repo, prNumber)
                .retrieve()
                .bodyToFlux(Map.class)
                .collectList()
                .block()
                .stream()
                .map(m -> (Map<String, Object>) m)
                .toList();

        return raw.stream()
                .map(m -> new FileDiff(
                        (String) m.get("filename"),
                        (String) m.get("status"),
                        intOf(m.get("additions")),
                        intOf(m.get("deletions")),
                        (String) m.get("patch")
                ))
                .toList();
    }

    private int intOf(Object o) {
        return o == null ? 0 : ((Number) o).intValue();
    }

    /**
     * Posts a single GitHub "pull request review" containing a summary body plus
     * all inline comments in one API call (POST /repos/{owner}/{repo}/pulls/{pr}/reviews).
     * Returns the number of inline comments successfully included.
     */
    public int postReview(String owner, String repo, long prNumber, String headSha,
                           String summaryBody, List<Map<String, Object>> comments) {
        Map<String, Object> body = Map.of(
                "commit_id", headSha,
                "body", summaryBody,
                "event", "COMMENT",
                "comments", comments
        );

        try {
            githubWebClient.post()
                    .uri("/repos/{owner}/{repo}/pulls/{pr}/reviews", owner, repo, prNumber)
                    .bodyValue(body)
                    .retrieve()
                    .toBodilessEntity()
                    .block();
            return comments.size();
        } catch (Exception e) {
            log.error("Failed to post review to {}/{}#{}: {}", owner, repo, prNumber, e.getMessage());
            // Fall back to a plain issue comment so the author still gets feedback.
            postIssueComment(owner, repo, prNumber, summaryBody + "\n\n_(inline comments failed to post: "
                    + e.getMessage() + ")_");
            return 0;
        }
    }

    public void postIssueComment(String owner, String repo, long prNumber, String body) {
        githubWebClient.post()
                .uri("/repos/{owner}/{repo}/issues/{pr}/comments", owner, repo, prNumber)
                .bodyValue(Map.of("body", body))
                .retrieve()
                .toBodilessEntity()
                .block();
    }
}

