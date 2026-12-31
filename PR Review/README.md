# 🤖 AI Code Review / PR Assistant

A Spring Boot service that listens to **GitHub Pull Request webhooks**, fetches the diff, runs it through an **LLM** (OpenAI-compatible API or a local **Ollama** model) with a structured prompt to spot bugs, security issues, and Spring Boot anti-patterns, and posts the findings back as **inline review comments** on the pull request.

Built to demonstrate: webhook/event-driven design, async background processing (so GitHub's ~10s webhook timeout is never blocked), structured JSON output parsing from an LLM, and real developer tooling.

---

## Table of contents

- [How it works](#how-it-works)
- [Architecture / package layout](#architecture--package-layout)
- [Request flow, step by step](#request-flow-step-by-step)
- [Configuration](#configuration)
- [Running locally](#running-locally)
- [Testing](#testing)
- [REST API](#rest-api)
- [Design notes & trade-offs](#design-notes--trade-offs)
- [Possible extensions](#possible-extensions)

---

## How it works

1. GitHub sends a `pull_request` webhook event (opened / synchronize / reopened / ready_for_review) to `POST /webhooks/github`.
2. The controller verifies the request's `X-Hub-Signature-256` HMAC header against the configured webhook secret, then **immediately returns `202 Accepted`** and hands the work off to a background thread pool (`@Async`). This is critical — GitHub considers a webhook delivery failed if it doesn't get a response within ~10 seconds, and an LLM call can easily take longer.
3. In the background, the service:
   - Fetches the list of changed files + unified diff patches from the GitHub REST API (`GET /pulls/{n}/files`).
   - Parses each file's patch to find the **added (right-side) lines** and their new-file line numbers (this is what makes it possible to post *inline* comments at the correct line).
   - Builds a structured prompt per file and sends it to the configured LLM, asking for **strict JSON** findings (bug/security/performance/Spring-anti-pattern, severity, message, suggested fix, line number).
   - Validates that every returned line number actually exists in the diff (defends against model hallucination).
   - Posts a single GitHub "pull request review" with all inline comments plus a summary body. Falls back to a plain issue comment if the review API call fails.
4. The whole run is tracked in an H2-backed `ReviewRun` entity (`PENDING → IN_PROGRESS → COMPLETED/FAILED`) so you can audit what happened, even for webhook deliveries that failed.

---

## Architecture / package layout

```
com.prreview
├── PrReviewAssistantApplication   – @SpringBootApplication, @EnableAsync
├── config/
│   ├── AsyncConfig                – dedicated ThreadPoolTaskExecutor ("reviewExecutor") for review jobs
│   ├── WebClientConfig            – WebClient beans: GitHub API, OpenAI-compatible API, Ollama
│   ├── GitHubProperties           – github.* config (token, webhook secret, api base url, bot username)
│   ├── LlmProperties              – llm.* config (provider, api key, base url, model, temperature)
│   └── RagProperties              – rag.* config (ollama-base-url, chat-model-name) for local models
├── webhook/
│   ├── GitHubWebhookController    – POST /webhooks/github entry point
│   ├── GitHubSignatureVerifier    – HMAC-SHA256 signature validation
│   └── dto/                       – PullRequestEvent / PullRequestDto / RepositoryDto (Jackson mapping of the GitHub payload)
├── service/
│   ├── GitHubClientService        – fetch changed files, post review / issue comments via GitHub REST API
│   ├── DiffParserService          – unified-diff parsing → added lines with new-file line numbers
│   ├── PromptBuilder              – builds the system + user prompt sent to the LLM
│   ├── LlmReviewService           – calls OpenAI-compatible API or Ollama, parses strict-JSON response
│   └── ReviewOrchestratorService  – @Async entry point that ties the above together end-to-end
├── model/
│   ├── FileDiff                   – a changed file + its parsed added lines
│   └── ReviewResult                – structured LLM output (summary + list of findings)
├── entity/ReviewRun                – JPA entity tracking each review job's status
├── repository/ReviewRunRepository – Spring Data JPA repository
└── controller/ReviewStatusController – GET /api/review-runs[/{id}] status/audit endpoints
```

---

## Request flow, step by step

```
GitHub ──POST /webhooks/github──▶ GitHubWebhookController
                                       │ verify HMAC signature (GitHubSignatureVerifier)
                                       │ parse payload (PullRequestEvent)
                                       │ save ReviewRun(PENDING)
                                       │ orchestrator.reviewPullRequestAsync(...)  ◀── fire & forget
                                       ▼
                                  202 Accepted  (returned to GitHub immediately)

   ── meanwhile, on "reviewExecutor" thread pool ──

ReviewOrchestratorService
   │ mark ReviewRun IN_PROGRESS
   │ GitHubClientService.fetchChangedFiles()       → GET /pulls/{n}/files
   │ for each reviewable file (.java/.kt/.xml/.yml/.yaml/.properties):
   │     DiffParserService.populateAddedLines()    → added lines + new-file line numbers
   │     PromptBuilder.userPrompt(...)             → structured prompt with numbered diff
   │     LlmReviewService.reviewFile(...)          → calls LLM, parses strict JSON → ReviewResult
   │     filter out findings whose line isn't a real added line (anti-hallucination guard)
   │ GitHubClientService.postReview(...)           → POST /pulls/{n}/reviews (inline comments + summary)
   │ mark ReviewRun COMPLETED (or FAILED with the exception message)
```

---

## Configuration

All configuration lives in `src/main/resources/application.yml` and is overridable via environment variables.

### GitHub (`github.*`)

| Property | Env var | Default | Description |
|---|---|---|---|
| `github.token` | `GITHUB_TOKEN` | — | PAT / GitHub App installation token used to call the REST API |
| `github.webhook-secret` | `GITHUB_WEBHOOK_SECRET` | — | Secret configured on the GitHub webhook; used to validate `X-Hub-Signature-256` |
| `github.api-base-url` | `GITHUB_API_BASE_URL` | `https://api.github.com` | Override for GitHub Enterprise |
| `github.bot-username` | `GITHUB_BOT_USERNAME` | `pr-review-bot` | Reserved for avoiding replies to the bot's own comments |

### LLM — OpenAI-compatible provider (`llm.*`)

| Property | Env var | Default | Description |
|---|---|---|---|
| `llm.provider` | `LLM_PROVIDER` | `ollama` | `openai` or `ollama` |
| `llm.api-key` | `LLM_API_KEY` | — | API key for OpenAI-compatible providers |
| `llm.base-url` | `LLM_BASE_URL` | `https://api.openai.com/v1` | Base URL (swap for any OpenAI-compatible endpoint) |
| `llm.model` | `LLM_MODEL` | `gpt-4o-mini` | Model name |
| `llm.temperature` | — | `0.2` | Sampling temperature |
| `llm.max-diff-chars-per-chunk` | — | `6000` | Reserved for future diff-chunking of very large files |

### LLM — local Ollama provider (`rag.*`)

| Property | Env var | Default | Description |
|---|---|---|---|
| `rag.ollama-base-url` | `RAG_OLLAMA_BASE_URL` | `http://localhost:11434` | Local Ollama server |
| `rag.chat-model-name` | `RAG_CHAT_MODEL_NAME` | `qwen3:1.7b` | Model to use (must be pulled: `ollama pull qwen3:1.7b`) |

> When `llm.provider=ollama`, requests go to `rag.ollama-base-url` / `rag.chat-model-name` via `/api/chat` with `format: json`. `<think>...</think>` reasoning blocks some local models emit are automatically stripped before JSON parsing. When `llm.provider=openai`, requests go to `llm.base-url` / `llm.model` via `/chat/completions` with `response_format: json_object`.

### Database

Uses an embedded **H2** file database (`./data/prreview`) by default — zero setup. Browse it at `http://localhost:8080/h2-console` (JDBC URL `jdbc:h2:file:./data/prreview`, user `sa`, empty password).

---

## Running locally

### Prerequisites
- Java 17+, Maven
- Either:
  - **Local LLM (no API key needed):** [Ollama](https://ollama.com) running, with the model pulled: `ollama pull qwen3:1.7b`
  - **OpenAI-compatible API:** an API key

### Start the app

```powershell
$env:GITHUB_TOKEN = "ghp_..."                # PAT with 'repo' scope
$env:GITHUB_WEBHOOK_SECRET = "some-secret"    # must match what you configure on the GitHub webhook
$env:LLM_PROVIDER = "ollama"                  # or "openai"
mvn spring-boot:run
```

### Expose it to GitHub

GitHub needs to reach your webhook endpoint over the internet, so use a tunnel for local dev:

```powershell
ngrok http 8080
```

### Configure the webhook on your GitHub repo

Repo → **Settings → Webhooks → Add webhook**:
- Payload URL: `https://<ngrok-id>.ngrok-free.app/webhooks/github`
- Content type: `application/json`
- Secret: same value as `GITHUB_WEBHOOK_SECRET`
- Events: **"Pull requests"**

Open or push to a pull request with Java file changes — within a few seconds you should see an AI-generated review posted inline on the PR.

---

## Testing

### 1. Unit tests
```powershell
mvn test
```
Covers:
- `GitHubSignatureVerifierTest` — valid / tampered / missing signature, and "no secret configured" cases
- `DiffParserServiceTest` — unified-diff parsing → correct new-file line numbers

### 2. Simulate a webhook without a real GitHub repo

Two helper files are provided under `scripts/`:

- `scripts/sample-pull-request-opened.json` — a fake `pull_request.opened` payload
- `scripts/send-test-webhook.ps1` — computes the correct HMAC-SHA256 signature and POSTs the payload

```powershell
$env:GITHUB_WEBHOOK_SECRET = "test-secret"
$env:GITHUB_TOKEN = "dummy"
$env:LLM_PROVIDER = "ollama"
mvn spring-boot:run
```
In another terminal:
```powershell
.\scripts\send-test-webhook.ps1
```
Expected: an immediate `202 Accepted` with a `reviewRunId`. Since the sample payload points at a repo/PR that doesn't exist, the background job will fail at the GitHub API call step — but that still proves signature verification, the async pipeline, and status tracking all work end-to-end:

```powershell
Invoke-RestMethod http://localhost:8080/api/review-runs/1 | ConvertTo-Json
```

### 3. Full real end-to-end test
Point the webhook at a real repo (see [Running locally](#running-locally)) with a valid `GITHUB_TOKEN` and open/update a real PR.

---

## REST API

| Endpoint | Method | Description |
|---|---|---|
| `/webhooks/github` | `POST` | GitHub webhook receiver (`pull_request` events) |
| `/api/review-runs` | `GET` | Last 20 review runs, most recent first |
| `/api/review-runs/{id}` | `GET` | Status/details of a single review run |
| `/h2-console` | `GET` | H2 database browser (dev only) |

### Example `ReviewRun` response
```json
{
  "id": 1,
  "repoFullName": "octocat/hello-world",
  "prNumber": 42,
  "headSha": "abc123headsha",
  "status": "COMPLETED",
  "commentsPosted": 3,
  "errorMessage": null,
  "createdAt": "2027-01-01T00:32:00Z",
  "updatedAt": "2027-01-01T00:32:12Z"
}
```

---

## Design notes & trade-offs

- **Why `@Async` instead of Kafka/RabbitMQ?** A dedicated `ThreadPoolTaskExecutor` is enough to solve GitHub's webhook timeout problem with far less operational overhead than a broker. The `ReviewOrchestratorService.reviewPullRequestAsync(...)` method is the single integration point — swapping it for a message-queue-backed consumer (publish a `ReviewRequested` event from the controller, consume it from a Kafka/RabbitMQ listener) is a drop-in change if you need multi-instance scaling or guaranteed delivery/retries.
- **Anti-hallucination guard:** findings whose `line` doesn't match a real added line in the diff are silently dropped rather than posted at the wrong location or rejected by the GitHub API.
- **Only added lines are sent to the model** — this keeps prompts small, cheap, and focused on what the PR author actually changed, and guarantees every finding maps to a valid inline-comment position (GitHub only allows commenting on lines present in the diff).
- **Strict JSON output** is enforced via `response_format: json_object` (OpenAI) / `format: json` (Ollama), with markdown-fence and `<think>` tag stripping as a defensive second layer.
- **One GitHub review per PR run** (not one comment per finding) — fewer API calls, and GitHub renders it as a single coherent review with a summary.
- **Status tracked in H2** so failures (bad token, model errors, parsing issues) are visible and auditable instead of silently disappearing in a background thread.

## Possible extensions

- Swap `@Async` for Kafka/RabbitMQ to support multiple instances and retry/backoff on failure.
- Chunk very large diffs (`llm.max-diff-chars-per-chunk` is already reserved for this).
- Add a GitHub App (JWT + installation tokens) instead of a static PAT for multi-repo/org support.
- De-duplicate comments across `synchronize` events (don't re-post the same finding on every push).
- Add a `/health` style endpoint that pings the configured LLM provider.

