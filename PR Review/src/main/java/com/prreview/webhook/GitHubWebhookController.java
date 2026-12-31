package com.prreview.webhook;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.prreview.config.GitHubProperties;
import com.prreview.entity.ReviewRun;
import com.prreview.repository.ReviewRunRepository;
import com.prreview.service.ReviewOrchestratorService;
import com.prreview.webhook.dto.PullRequestEvent;
import jakarta.servlet.http.HttpServletRequest;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.Map;

/**
 * Entry point for GitHub webhook deliveries. Validates the HMAC signature,
 * then - for reviewable pull_request events - immediately kicks off async
 * processing and returns 202 Accepted so GitHub's webhook delivery (which
 * times out around 10s) never blocks on the LLM call.
 */
@RestController
@RequestMapping("/webhooks/github")
public class GitHubWebhookController {

    private static final Logger log = LoggerFactory.getLogger(GitHubWebhookController.class);

    private final GitHubSignatureVerifier signatureVerifier;
    private final GitHubProperties gitHubProperties;
    private final ObjectMapper objectMapper;
    private final ReviewOrchestratorService orchestratorService;
    private final ReviewRunRepository reviewRunRepository;

    public GitHubWebhookController(GitHubSignatureVerifier signatureVerifier,
                                    GitHubProperties gitHubProperties,
                                    ObjectMapper objectMapper,
                                    ReviewOrchestratorService orchestratorService,
                                    ReviewRunRepository reviewRunRepository) {
        this.signatureVerifier = signatureVerifier;
        this.gitHubProperties = gitHubProperties;
        this.objectMapper = objectMapper;
        this.orchestratorService = orchestratorService;
        this.reviewRunRepository = reviewRunRepository;
    }

    @PostMapping
    public ResponseEntity<Map<String, Object>> handleWebhook(
            @RequestHeader(value = "X-GitHub-Event", required = false) String eventType,
            @RequestHeader(value = "X-Hub-Signature-256", required = false) String signature,
            HttpServletRequest request) throws Exception {

        String rawBody = new String(request.getInputStream().readAllBytes(), java.nio.charset.StandardCharsets.UTF_8);

        if (!signatureVerifier.isValid(rawBody, signature, gitHubProperties.getWebhookSecret())) {
            log.warn("Rejected webhook delivery with invalid signature");
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED).body(Map.of("error", "invalid signature"));
        }

        if (!"pull_request".equals(eventType)) {
            return ResponseEntity.ok(Map.of("status", "ignored", "reason", "not a pull_request event"));
        }

        PullRequestEvent event = objectMapper.readValue(rawBody, PullRequestEvent.class);

        if (!event.isReviewableAction()) {
            return ResponseEntity.ok(Map.of("status", "ignored", "reason", "action=" + event.getAction()));
        }

        String owner = event.getRepository().getOwner().getLogin();
        String repo = event.getRepository().getName();
        long prNumber = event.getPullRequest().getNumber();
        String headSha = event.getPullRequest().getHead().getSha();

        ReviewRun run = reviewRunRepository.save(new ReviewRun(owner + "/" + repo, prNumber, headSha));

        orchestratorService.reviewPullRequestAsync(
                owner, repo, prNumber, headSha,
                event.getPullRequest().getTitle(), event.getPullRequest().getBody(),
                run.getId()
        );

        return ResponseEntity.accepted().body(Map.of(
                "status", "accepted",
                "reviewRunId", run.getId(),
                "repo", owner + "/" + repo,
                "pr", prNumber
        ));
    }
}

